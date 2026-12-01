package com.foodrescue.catalog.application.port.out;

public interface ICatalogImageStorage {
    String save(byte[] contents, String extension);
}
