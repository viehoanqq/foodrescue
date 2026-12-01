package com.foodrescue.catalog.infrastructure.adapter.out.storage;

import com.foodrescue.catalog.application.port.out.ICatalogImageStorage;
import com.foodrescue.catalog.domain.exception.CatalogException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LocalCatalogImageStorage implements ICatalogImageStorage {
    private final Path root;

    public LocalCatalogImageStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public String save(byte[] contents, String extension) {
        Path directory = root.resolve("catalog-images").normalize();
        if (!directory.startsWith(root)) {
            throw new CatalogException(500, "UPLOAD_FAILED", "Không thể lưu ảnh");
        }
        Path target = directory.resolve(UUID.randomUUID() + extension);
        try {
            Files.createDirectories(directory);
            Files.write(target, contents, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return "/uploads/catalog-images/" + target.getFileName();
        } catch (IOException ex) {
            throw new CatalogException(500, "UPLOAD_FAILED", "Không thể lưu ảnh");
        }
    }
}
