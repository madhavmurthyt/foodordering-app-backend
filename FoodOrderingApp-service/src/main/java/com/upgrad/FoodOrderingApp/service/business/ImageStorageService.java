package com.upgrad.FoodOrderingApp.service.business;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/**
 * Abstraction for image storage.
 * Default implementation stores on local disk; swap for S3 adapter later.
 */
public interface ImageStorageService {

    /**
     * Store an image and return the stored filename.
     */
    String store(String filename, InputStream inputStream) throws IOException;

    /**
     * Store a thumbnail and return the stored filename.
     */
    String storeThumbnail(String filename, InputStream inputStream) throws IOException;

    /**
     * Resolve the path for a given filename.
     */
    Path resolve(String filename);

    /**
     * Delete a file by name.
     */
    void delete(String filename) throws IOException;

    /**
     * Check if a file exists.
     */
    boolean exists(String filename);
}
