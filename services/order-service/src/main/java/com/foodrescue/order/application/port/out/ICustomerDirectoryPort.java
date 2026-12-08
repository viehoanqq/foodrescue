package com.foodrescue.order.application.port.out;

import java.util.List;
import java.util.Map;

public interface ICustomerDirectoryPort {
    CustomerContact findContact(Long customerId);
    Map<Long, CustomerContact> findContacts(List<Long> customerIds);

    record CustomerContact(String fullName, String phone) {}
}
