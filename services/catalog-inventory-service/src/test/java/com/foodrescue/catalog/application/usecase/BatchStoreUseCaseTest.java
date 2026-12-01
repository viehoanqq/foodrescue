package com.foodrescue.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.foodrescue.catalog.application.port.out.IBatchStorePort;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.RescueBatch;
import com.foodrescue.catalog.domain.model.enums.BatchStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BatchStoreUseCaseTest {
    private final IBatchStorePort port = mock(IBatchStorePort.class);
    private final BatchStoreUseCase useCase = new BatchStoreUseCase(port);

    @Test
    void getByIdReturnsBatchWhenFound() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 22, 18, 0);
        RescueBatch batch = new RescueBatch(12L, 4L, 2L, "Túi bánh", null, null,
                BigDecimal.valueOf(100_000), BigDecimal.valueOf(45_000), 10, 6,
                now, now.plusHours(2), BatchStatus.AVAILABLE, now.minusHours(1), 2L, false);
        when(port.findBatchById(12L)).thenReturn(Optional.of(batch));

        RescueBatch result = useCase.getById(12L);

        assertEquals(12L, result.id());
        assertEquals(4L, result.storeId());
        assertEquals(BigDecimal.valueOf(45_000), result.rescuePrice());
    }

    @Test
    void getByIdThrowsNotFoundWhenMissing() {
        when(port.findBatchById(99L)).thenReturn(Optional.empty());

        CatalogException error = assertThrows(CatalogException.class, () -> useCase.getById(99L));

        assertEquals("BATCH_NOT_FOUND", error.code());
        assertEquals(404, error.status());
    }
}
