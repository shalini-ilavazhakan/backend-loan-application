package com.loanecommerce.branch;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.branch.dto.AgentRequest;
import com.loanecommerce.branch.dto.BranchRequest;
import com.loanecommerce.branch.dto.BranchResponse;
import com.loanecommerce.common.dto.PageResponse;
import com.loanecommerce.common.security.SecurityUtils;
import com.loanecommerce.common.util.PageUtil;
import com.loanecommerce.user.dto.UserResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/branches")
@Tag(name = "Branches (admin)")
public class BranchController {

    private final BranchService branches;
    private final AgentService agents;

    public BranchController(BranchService branches, AgentService agents) {
        this.branches = branches;
        this.agents = agents;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    public List<BranchResponse> list() {
        return branches.listAll().stream().map(BranchResponse::from).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    public BranchResponse get(@PathVariable String id) {
        return BranchResponse.from(branches.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    public ResponseEntity<BranchResponse> create(@Valid @RequestBody BranchRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BranchResponse.from(branches.create(req, SecurityUtils.currentUserId())));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    public BranchResponse update(@PathVariable String id, @Valid @RequestBody BranchRequest req) {
        return BranchResponse.from(branches.update(id, req, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        branches.delete(id, SecurityUtils.currentUserId());
        return ResponseEntity.noContent().build();
    }

    // ---- agents under a branch ----

    @GetMapping("/{id}/agents")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE') and hasAuthority('USER_MANAGE')")
    public PageResponse<UserResponse> listAgents(@PathVariable String id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.from(
                agents.listForBranch(id, PageUtil.of(page, size, Sort.by("name"))), UserResponse::from);
    }

    @PostMapping("/{id}/agents")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE') and hasAuthority('USER_MANAGE')")
    public ResponseEntity<UserResponse> addAgent(@PathVariable String id, @Valid @RequestBody AgentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(UserResponse.from(agents.addToBranch(id, req, SecurityUtils.currentUserId())));
    }

    @PutMapping("/{id}/agents/{agentId}/profile")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE') and hasAuthority('USER_MANAGE')")
    public UserResponse updateAgentProfile(@PathVariable String id, @PathVariable String agentId,
            @Valid @RequestBody AgentRequest.Profile profile) {
        return UserResponse.from(agents.updateProfile(id, agentId, profile, SecurityUtils.currentUserId()));
    }
}
