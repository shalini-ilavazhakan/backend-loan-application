package com.loanecommerce.branch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BranchRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 30) @Pattern(regexp = "[A-Za-z0-9_-]+", message = "Code may contain letters, digits, - and _") String code,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 80) String state,
        @Size(max = 300) String address,
        Boolean isActive) {
}
