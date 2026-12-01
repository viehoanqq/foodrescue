package com.foodrescue.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.foodrescue.catalog.application.port.out.ICatalogImageStorage;
import com.foodrescue.catalog.domain.exception.CatalogException;
import org.junit.jupiter.api.Test;

class UploadCatalogImageUseCaseTest {
    private final ICatalogImageStorage storage = mock(ICatalogImageStorage.class);
    private final UploadCatalogImageUseCase useCase = new UploadCatalogImageUseCase(storage);

    @Test
    void uploadSavesJpegWithValidatedExtension() {
        byte[] jpeg = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0x00};
        when(storage.save(jpeg, ".jpg")).thenReturn("/uploads/catalog-images/test.jpg");

        String imageUrl = useCase.upload(jpeg, "image/jpeg");

        assertEquals("/uploads/catalog-images/test.jpg", imageUrl);
        verify(storage).save(jpeg, ".jpg");
    }

    @Test
    void uploadRejectsImageWithMismatchedSignature() {
        CatalogException error = assertThrows(CatalogException.class,
                () -> useCase.upload(new byte[] {1, 2, 3}, "image/png"));

        assertEquals("INVALID_FILE_TYPE", error.code());
        verifyNoInteractions(storage);
    }

    @Test
    void uploadRejectsEmptyAndOversizedFiles() {
        CatalogException emptyError = assertThrows(CatalogException.class,
                () -> useCase.upload(new byte[0], "image/jpeg"));
        CatalogException sizeError = assertThrows(CatalogException.class,
                () -> useCase.upload(new byte[5 * 1024 * 1024 + 1], "image/jpeg"));

        assertEquals("FILE_REQUIRED", emptyError.code());
        assertEquals("FILE_TOO_LARGE", sizeError.code());
        verifyNoInteractions(storage);
    }
}
