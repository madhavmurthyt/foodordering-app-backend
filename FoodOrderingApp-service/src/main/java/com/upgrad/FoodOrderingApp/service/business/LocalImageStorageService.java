package com.upgrad.FoodOrderingApp.service.business;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Service
public class LocalImageStorageService implements ImageStorageService {

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    private Path rootLocation;

    @PostConstruct
    public void init() {
        this.rootLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootLocation);
        } catch (IOException e) {
            throw new RuntimeException("Could not create upload directory: " + rootLocation, e);
        }
    }

    @Override
    public String store(String filename, InputStream inputStream) throws IOException {
        Path target = rootLocation.resolve(filename).normalize();
        Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
        return filename;
    }

    @Override
    public String storeThumbnail(String filename, InputStream inputStream) throws IOException {
        String thumbFilename = "thumb_" + filename;
        Path target = rootLocation.resolve(thumbFilename).normalize();
        Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
        return thumbFilename;
    }

    @Override
    public Path resolve(String filename) {
        return rootLocation.resolve(filename).normalize();
    }

    @Override
    public void delete(String filename) throws IOException {
        Path target = rootLocation.resolve(filename).normalize();
        Files.deleteIfExists(target);
    }

    @Override
    public boolean exists(String filename) {
        return Files.exists(rootLocation.resolve(filename).normalize());
    }
}
