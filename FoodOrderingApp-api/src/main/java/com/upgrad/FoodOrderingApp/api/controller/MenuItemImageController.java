package com.upgrad.FoodOrderingApp.api.controller;

import com.upgrad.FoodOrderingApp.service.business.ImageStorageService;
import com.upgrad.FoodOrderingApp.service.business.RoleGuard;
import com.upgrad.FoodOrderingApp.service.common.AppUtils;
import com.upgrad.FoodOrderingApp.service.dao.ItemDao;
import com.upgrad.FoodOrderingApp.service.entity.CustomerEntity;
import com.upgrad.FoodOrderingApp.service.entity.ItemEntity;
import com.upgrad.FoodOrderingApp.service.exception.AuthorizationFailedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@CrossOrigin
@RestController
public class MenuItemImageController {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_TYPES = Set.of(
        "image/jpeg", "image/png", "image/webp"
    );
    private static final int THUMB_SIZE = 200;

    @Autowired
    private RoleGuard roleGuard;

    @Autowired
    private ItemDao itemDao;

    @Autowired
    private ImageStorageService imageStorageService;

    @Transactional
    @RequestMapping(method = RequestMethod.POST, path = "/owner/menu-items/{itemId}/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> uploadImage(
            @RequestHeader("authorization") final String headerParam,
            @PathVariable("itemId") final String itemId,
            @RequestParam("file") MultipartFile file) throws AuthorizationFailedException {

        final String accessToken = AppUtils.getBearerAuthToken(headerParam);
        roleGuard.authorizeRole(accessToken, "RESTAURANT_OWNER");

        // Validate file presence
        if (file == null || file.isEmpty()) {
            return errorResponse("IMG-001", "File is required", HttpStatus.BAD_REQUEST);
        }

        // Validate file size
        if (file.getSize() > MAX_FILE_SIZE) {
            return errorResponse("IMG-002", "File exceeds maximum size of 5 MB", HttpStatus.BAD_REQUEST);
        }

        // Validate content type
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType.toLowerCase())) {
            return errorResponse("IMG-003", "Only JPEG, PNG, and WebP images are allowed", HttpStatus.BAD_REQUEST);
        }

        // Find the item
        ItemEntity item = itemDao.getItemById(itemId);
        if (item == null) {
            return errorResponse("INF-001", "Item not found", HttpStatus.NOT_FOUND);
        }

        try {
            // Delete old images if they exist
            deleteExistingImages(item);

            // Generate unique filename
            String extension = getExtension(contentType);
            String filename = UUID.randomUUID().toString() + extension;

            // Store original
            imageStorageService.store(filename, file.getInputStream());

            // Generate and store thumbnail
            BufferedImage originalImage = ImageIO.read(file.getInputStream());
            if (originalImage == null) {
                // Re-read from file since stream may have been consumed
                originalImage = ImageIO.read(new ByteArrayInputStream(file.getBytes()));
            }
            BufferedImage thumbnail = createThumbnail(originalImage);
            ByteArrayOutputStream thumbStream = new ByteArrayOutputStream();
            String formatName = extension.equals(".png") ? "png" : (extension.equals(".webp") ? "webp" : "jpg");
            ImageIO.write(thumbnail, formatName, thumbStream);
            String thumbFilename = imageStorageService.storeThumbnail(filename,
                new ByteArrayInputStream(thumbStream.toByteArray()));

            // Update DB
            String imageUrl = "/api/images/" + filename;
            String thumbnailUrl = "/api/images/" + thumbFilename;
            item.setImageUrl(imageUrl);
            item.setThumbnailUrl(thumbnailUrl);
            itemDao.updateItem(item);

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("item_id", item.getUuid());
            response.put("image_url", imageUrl);
            response.put("thumbnail_url", thumbnailUrl);
            response.put("message", "IMAGE UPLOADED SUCCESSFULLY");
            return new ResponseEntity<>(response, HttpStatus.OK);

        } catch (IOException e) {
            return errorResponse("IMG-006", "Failed to store image: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @RequestMapping(method = RequestMethod.GET, path = "/images/{filename:.+}")
    public ResponseEntity<Resource> serveImage(@PathVariable("filename") String filename) {
        try {
            Path filePath = imageStorageService.resolve(filename);
            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists() || !resource.isReadable()) {
                Map<String, Object> error = new HashMap<>();
                error.put("code", "IMG-004");
                error.put("message", "Image not found");
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }

            String contentType = Files.probeContentType(filePath);
            if (contentType == null) {
                contentType = "application/octet-stream";
            }

            return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .contentType(MediaType.parseMediaType(contentType))
                .body(resource);

        } catch (MalformedURLException e) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (IOException e) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Transactional
    @RequestMapping(method = RequestMethod.DELETE, path = "/owner/menu-items/{itemId}/image",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> deleteImage(
            @RequestHeader("authorization") final String headerParam,
            @PathVariable("itemId") final String itemId) throws AuthorizationFailedException {

        final String accessToken = AppUtils.getBearerAuthToken(headerParam);
        roleGuard.authorizeRole(accessToken, "RESTAURANT_OWNER");

        ItemEntity item = itemDao.getItemById(itemId);
        if (item == null) {
            return errorResponse("INF-001", "Item not found", HttpStatus.NOT_FOUND);
        }

        if (item.getImageUrl() == null && item.getThumbnailUrl() == null) {
            return errorResponse("IMG-005", "No image found for this item", HttpStatus.NOT_FOUND);
        }

        try {
            deleteExistingImages(item);
        } catch (IOException e) {
            // Log but continue to null the DB columns
        }

        item.setImageUrl(null);
        item.setThumbnailUrl(null);
        itemDao.updateItem(item);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("item_id", item.getUuid());
        response.put("message", "IMAGE DELETED SUCCESSFULLY");
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    private void deleteExistingImages(ItemEntity item) throws IOException {
        if (item.getImageUrl() != null) {
            String oldFilename = extractFilename(item.getImageUrl());
            if (oldFilename != null) {
                imageStorageService.delete(oldFilename);
            }
        }
        if (item.getThumbnailUrl() != null) {
            String oldThumb = extractFilename(item.getThumbnailUrl());
            if (oldThumb != null) {
                imageStorageService.delete(oldThumb);
            }
        }
    }

    private String extractFilename(String url) {
        if (url == null) return null;
        int lastSlash = url.lastIndexOf('/');
        return lastSlash >= 0 ? url.substring(lastSlash + 1) : url;
    }

    private BufferedImage createThumbnail(BufferedImage original) {
        BufferedImage thumbnail = new BufferedImage(THUMB_SIZE, THUMB_SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = thumbnail.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(original, 0, 0, THUMB_SIZE, THUMB_SIZE, null);
        g.dispose();
        return thumbnail;
    }

    private String getExtension(String contentType) {
        switch (contentType.toLowerCase()) {
            case "image/png": return ".png";
            case "image/webp": return ".webp";
            default: return ".jpg";
        }
    }

    private ResponseEntity<Map<String, Object>> errorResponse(String code, String message, HttpStatus status) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        return new ResponseEntity<>(error, status);
    }
}
