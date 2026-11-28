package com.loanecommerce.branch.dto;

import com.loanecommerce.branch.Branch;

public record BranchResponse(String id, String name, String code, String city, String state, String address,
        boolean isActive) {

    public static BranchResponse from(Branch b) {
        return new BranchResponse(b.id(), b.name(), b.code(), b.city(), b.state(), b.address(), b.isActive());
    }
}
