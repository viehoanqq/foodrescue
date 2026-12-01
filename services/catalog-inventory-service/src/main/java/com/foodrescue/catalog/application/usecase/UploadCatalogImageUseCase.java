package com.foodrescue.catalog.application.usecase;

import com.foodrescue.catalog.application.port.out.ICatalogImageStorage;
import com.foodrescue.catalog.domain.exception.CatalogException;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class UploadCatalogImageUseCase {
    private static final int MAX_FILE_SIZE = 5 * 1024 * 1024;
    private final ICatalogImageStorage storage;

    public UploadCatalogImageUseCase(ICatalogImageStorage storage) {
        this.storage = storage;
    }

    public String upload(byte[] contents, String contentType) {
        if (contents == null || contents.length == 0) {
            throw new CatalogException(400, "FILE_REQUIRED", "Vui lòng chọn ảnh");
        }
        if (contents.length > MAX_FILE_SIZE) {
            throw new CatalogException(413, "FILE_TOO_LARGE", "Ảnh không được vượt quá 5 MB");
        }
        String type = contentType == null ? "" : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        String extension = switch (type) {
            case "image/jpeg" -> jpeg(contents) ? ".jpg" : null;
            case "image/png" -> png(contents) ? ".png" : null;
            case "image/webp" -> webp(contents) ? ".webp" : null;
            default -> null;
        };
        if (extension == null) {
            throw new CatalogException(400, "INVALID_FILE_TYPE", "Chỉ hỗ trợ ảnh JPEG, PNG hoặc WebP");
        }
        return storage.save(contents, extension);
    }

    private boolean jpeg(byte[] bytes) {
        return bytes.length >= 3 && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff;
    }

    private boolean png(byte[] bytes) {
        byte[] signature = {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a};
        if (bytes.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != signature[i]) return false;
        }
        return true;
    }

    private boolean webp(byte[] bytes) {
        return bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I'
                && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }
}
