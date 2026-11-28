package com.loanecommerce.publicapi.dto;

import com.loanecommerce.branch.Branch;
import com.loanecommerce.user.AgentProfile;
import com.loanecommerce.user.User;

/**
 * Public contact card of an agent. Built field by field from the agentProfile only: the login mobile, login
 * email, user id, permissions and status are deliberately not present.
 */
public record PublicAgentResponse(
        String name,
        String designation,
        String publicMobile,
        String publicEmail,
        String whatsapp,
        String photoUrl,
        String branchName,
        String branchCode,
        String city) {

    public static PublicAgentResponse from(User user, Branch branch) {
        AgentProfile p = user.getAgentProfile();
        return new PublicAgentResponse(user.getName(), p.designation(), p.publicMobile(), p.publicEmail(),
                p.whatsapp(), p.photoUrl(), branch.name(), branch.code(), branch.city());
    }
}
