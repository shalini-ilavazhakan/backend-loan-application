package com.loanecommerce.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.loanecommerce.product.ProductStatus;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProductRequest(
        @NotBlank @Size(max = 50) @Pattern(regexp = "[A-Za-z0-9._-]+", message = "SKU may contain letters, digits, . - and _") String sku,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 5000) String description,
        @NotBlank String categoryId,
        @NotNull @DecimalMin(value = "0.00", message = "Price cannot be negative") @Digits(integer = 12, fraction = 2) BigDecimal price,
        @Size(max = 10) List<@NotBlank @Size(max = 500) String> images,
        @Size(max = 50) Map<@NotBlank @Size(max = 80) String, @Size(max = 300) String> specs,
        ProductStatus status) {
}
