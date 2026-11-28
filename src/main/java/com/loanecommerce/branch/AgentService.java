package com.loanecommerce.branch;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.loanecommerce.branch.dto.AgentRequest;
import com.loanecommerce.common.util.EmailUtil;
import com.loanecommerce.common.util.PhoneUtil;
import com.loanecommerce.user.AgentProfile;
import com.loanecommerce.user.CreateUserCommand;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserService;

/** Agents are ordinary users that belong to a branch and carry a public agentProfile. */
@Service
public class AgentService {

    private final BranchService branches;
    private final UserService users;

    public AgentService(BranchService branches, UserService users) {
        this.branches = branches;
        this.users = users;
    }

    public Page<User> listForBranch(String branchId, Pageable pageable) {
        branches.get(branchId);
        return users.list(null, branchId, null, pageable);
    }

    public User addToBranch(String branchId, AgentRequest req, String actorId) {
        branches.get(branchId);
        return users.create(new CreateUserCommand(req.name(), req.mobile(), req.email(), req.permissions(),
                branchId, toProfile(req.agentProfile())), actorId);
    }

    public User updateProfile(String branchId, String agentId, AgentRequest.Profile profile, String actorId) {
        branches.get(branchId);
        return users.updateAgentProfile(agentId, branchId, toProfile(profile), actorId);
    }

    /** Active agents who opted in to the website, for the given active branches. */
    public List<User> publicAgents(Collection<Branch> activeBranches) {
        return users.findPublicAgents(activeBranches.stream().map(Branch::id).toList());
    }

    static AgentProfile toProfile(AgentRequest.Profile p) {
        return new AgentProfile(
                blankToNull(p.designation()),
                p.publicMobile() == null || p.publicMobile().isBlank() ? null : PhoneUtil.normalize(p.publicMobile()),
                EmailUtil.normalizeOptional(p.publicEmail()),
                p.whatsapp() == null || p.whatsapp().isBlank() ? null : PhoneUtil.normalize(p.whatsapp()),
                blankToNull(p.photoUrl()),
                p.showOnWebsite() != null && p.showOnWebsite());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
