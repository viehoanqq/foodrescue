package com.foodrescue.catalog.api;

import com.foodrescue.catalog.domain.model.CatalogStoreSummary;
import com.foodrescue.catalog.domain.model.RouteMetrics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PublicBatchControllerTest {
    private final CatalogStoreSummary store = new CatalogStoreSummary(
            1L, "Demo", null, "0900000000", "Ho Chi Minh", null,
            null, null, null, 0, null, null, null);

    @Test
    void storeWithoutCustomerLocationHasNoDistance() {
        var response = PublicBatchController.StoreResponse.from(store, null);

        assertNull(response.distanceKm());
        assertNull(response.travelMinutes());
        assertNull(response.distanceSource());
    }

    @Test
    void storeWithRouteIncludesTravelInformation() {
        var response = PublicBatchController.StoreResponse.from(store, new RouteMetrics(2.5, 8));

        assertEquals(2.5, response.distanceKm());
        assertEquals(8.0, response.travelMinutes());
        assertEquals("OSRM", response.distanceSource());
    }
}
