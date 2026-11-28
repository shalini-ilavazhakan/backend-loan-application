package com.loanecommerce.publicapi.dto;

import com.loanecommerce.branch.Branch;

public record PublicBranchResponse(String id, String name, String code, String city, String state, String address) {

    public static PublicBranchResponse from(Branch b) {
        return new PublicBranchResponse(b.id(), b.name(), b.code(), b.city(), b.state(), b.address());
    }
}
