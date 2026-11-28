package com.loanecommerce.customer.dto;

import java.time.Instant;

import com.loanecommerce.customer.Customer;

public record CustomerResponse(String customerId, String name, String mobile, Instant createdAt) {

    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.customerId(), c.name(), c.mobile(), c.createdAt());
    }
}
