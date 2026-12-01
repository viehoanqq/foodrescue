package com.foodrescue.catalog.application.port.out;

import com.foodrescue.catalog.domain.model.StoreProjectionPage;

public interface IStoreProjectionSourcePort {
    StoreProjectionPage findSnapshots(int page, int size);
}
