package com.loanecommerce.customer;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A loan customer. Created by agents with just a name and mobile number; customers never log in. */
@Document("customers")
public record Customer(
        @Id String id,
        String customerId,
        String name,
        String mobile,
        String createdBy,
        Instant createdAt) {
}
