package com.loanecommerce.user.dto;

import java.time.Instant;
import java.util.List;

import com.loanecommerce.user.AgentProfile;
import com.loanecommerce.user.Permission;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserStatus;

/** Admin/self view of a user. Never exposed on public endpoints. */
public record UserResponse(
        String id,
        String name,
        String mobile,
        String email,
        UserStatus status,
        List<String> permissions,
        String branchId,
        AgentProfile agentProfile,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt) {

    public static UserResponse from(User u) {
        return new UserResponse(
                u.getId(), u.getName(), u.getMobile(), u.getEmail(), u.getStatus(),
                u.getPermissions().stream().map(Permission::name).sorted().toList(),
                u.getBranchId(), u.getAgentProfile(), u.getLastLoginAt(), u.getCreatedAt(), u.getUpdatedAt());
    }
}
