package com.loanecommerce.branch.dto;

import java.util.Set;

import com.loanecommerce.user.Permission;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Adds an agent under a branch: creates a login user with branchId, agentProfile and the chosen permissions. */
public record AgentRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank String mobile,
        @Email @Size(max = 254) String email,
        @NotNull Set<@NotNull Permission> permissions,
        @NotNull @Valid Profile agentProfile) {

    public record Profile(
            @Size(max = 100) String designation,
            String publicMobile,
            @Email @Size(max = 254) String publicEmail,
            String whatsapp,
            @Size(max = 500) String photoUrl,
            Boolean showOnWebsite) {
    }
}
