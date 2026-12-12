package com.stockflow.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class ProductImageStorageService {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private final Path root;

    public ProductImageStorageService(
            @Value("${app.uploads.product-images-dir:uploads/products}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    public String store(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image file.");
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Product images must be 5 MB or smaller.");
        }

        try {
            byte[] content = image.getBytes();
            String extension = detectExtension(content);
            Files.createDirectories(root);
            String filename = UUID.randomUUID() + extension;
            Path destination = root.resolve(filename).normalize();
            if (!destination.startsWith(root)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image file.");
            }
            Files.write(destination, content);
            return "/uploads/products/" + filename;
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not store product image.", exception);
        }
    }

    public String resourceLocation() {
        return root.toUri().toString();
    }

    private String detectExtension(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47
                && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A) {
            return ".png";
        }
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return ".webp";
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a valid JPEG, PNG, or WebP image.");
    }
}
