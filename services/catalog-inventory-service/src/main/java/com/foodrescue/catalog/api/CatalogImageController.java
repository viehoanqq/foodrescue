package com.foodrescue.catalog.api;

import com.foodrescue.catalog.application.usecase.UploadCatalogImageUseCase;
import com.foodrescue.catalog.domain.exception.CatalogException;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Ảnh danh mục")
public class CatalogImageController {
    private final UploadCatalogImageUseCase images;

    public CatalogImageController(UploadCatalogImageUseCase images) {
        this.images = images;
    }

    @PostMapping(path = "/api/catalog/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SecurityRequirement(name = "bearerAuth")
    public ImageResponse upload(@RequestParam("file") MultipartFile file) {
        try {
            return new ImageResponse(images.upload(file.getBytes(), file.getContentType()));
        } catch (IOException ex) {
            throw new CatalogException(HttpStatus.INTERNAL_SERVER_ERROR.value(),
                    "UPLOAD_FAILED", "Không thể đọc ảnh tải lên");
        }
    }

    public record ImageResponse(String imageUrl) {}
}
