package com.loanecommerce.user;

import java.util.Set;

/** Internal command so the branch module can reuse user creation when adding agents (phase 3). */
public record CreateUserCommand(
        String name,
        String mobile,
        String email,
        Set<Permission> permissions,
        String branchId,
        AgentProfile agentProfile) {
}
