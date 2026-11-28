package com.loanecommerce.branch;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("branches")
public record Branch(
        @Id String id,
        String name,
        String code,
        String city,
        String state,
        String address,
        boolean isActive) {
}
