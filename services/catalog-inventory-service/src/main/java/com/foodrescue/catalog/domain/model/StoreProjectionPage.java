package com.foodrescue.catalog.domain.model;

import java.util.List;

public record StoreProjectionPage(List<CatalogStore> content, int page, int size,
        long totalElements, long totalPages) {}
