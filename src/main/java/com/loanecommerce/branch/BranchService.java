package com.loanecommerce.branch;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.branch.dto.BranchRequest;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.user.UserService;

@Service
public class BranchService {

    private final BranchRepository repo;
    private final UserService users;
    private final AuditService audit;

    public BranchService(BranchRepository repo, UserService users, AuditService audit) {
        this.repo = repo;
        this.users = users;
        this.audit = audit;
    }

    public Branch create(BranchRequest req, String actorId) {
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (repo.existsByCode(code)) {
            throw new ConflictException("DUPLICATE_BRANCH_CODE", "A branch with this code already exists");
        }
        Branch saved = repo.save(new Branch(null, req.name().trim(), code, req.city().trim(), req.state().trim(),
                trimOrNull(req.address()), req.isActive() == null || req.isActive()));
        audit.log(actorId, "BRANCH_CREATED", "branch", saved.id(), Map.of("code", code));
        return saved;
    }

    public Branch update(String id, BranchRequest req, String actorId) {
        Branch current = get(id);
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (!code.equals(current.code()) && repo.existsByCode(code)) {
            throw new ConflictException("DUPLICATE_BRANCH_CODE", "A branch with this code already exists");
        }
        Branch saved = repo.save(new Branch(id, req.name().trim(), code, req.city().trim(), req.state().trim(),
                trimOrNull(req.address()), req.isActive() == null ? current.isActive() : req.isActive()));
        audit.log(actorId, "BRANCH_UPDATED", "branch", id, Map.of("code", code));
        return saved;
    }

    public void delete(String id, String actorId) {
        Branch b = get(id);
        if (users.countByBranchId(id) > 0) {
            throw new ConflictException("BRANCH_HAS_AGENTS",
                    "This branch still has agents. Deactivate it instead of deleting.");
        }
        repo.deleteById(id);
        audit.log(actorId, "BRANCH_DELETED", "branch", id, Map.of("code", b.code()));
    }

    public Branch get(String id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Branch not found"));
    }

    public List<Branch> listAll() {
        return repo.findAll(org.springframework.data.domain.Sort.by("name"));
    }

    public List<Branch> listActive() {
        return repo.findByIsActiveTrueOrderByNameAsc();
    }

    /** Active branches, optionally limited to one city (case-insensitive exact match). */
    public List<Branch> listActiveByCity(String city) {
        List<Branch> active = listActive();
        if (city == null || city.isBlank()) {
            return active;
        }
        String wanted = city.trim().toLowerCase(Locale.ROOT);
        return active.stream().filter(b -> b.city().toLowerCase(Locale.ROOT).equals(wanted)).toList();
    }

    public List<String> listActiveCities() {
        return listActive().stream().map(Branch::city).distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private static String trimOrNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
