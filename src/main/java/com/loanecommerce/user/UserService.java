package com.loanecommerce.user;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.common.util.EmailUtil;
import com.loanecommerce.common.util.PhoneUtil;

@Service
public class UserService {

    private final UserRepository repo;
    private final MongoTemplate mongo;
    private final Clock clock;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    public UserService(UserRepository repo, MongoTemplate mongo, Clock clock, AuditService audit,
            ApplicationEventPublisher events) {
        this.repo = repo;
        this.mongo = mongo;
        this.clock = clock;
        this.audit = audit;
        this.events = events;
    }

    public User create(CreateUserCommand cmd, String actorId) {
        String mobile = PhoneUtil.normalize(cmd.mobile());
        String email = EmailUtil.normalizeOptional(cmd.email());

        if (repo.existsByMobile(mobile)) {
            throw new ConflictException("DUPLICATE_MOBILE", "A user with this mobile number already exists");
        }
        if (email != null && repo.existsByEmail(email)) {
            throw new ConflictException("DUPLICATE_EMAIL", "A user with this email address already exists");
        }

        User u = new User();
        u.setName(cmd.name().trim());
        u.setMobile(mobile);
        u.setEmail(email);
        u.setStatus(UserStatus.ACTIVE);
        u.setPermissions(cmd.permissions() == null ? Set.of() : Set.copyOf(cmd.permissions()));
        u.setBranchId(cmd.branchId());
        u.setAgentProfile(cmd.agentProfile());
        var now = clock.instant();
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        User saved = repo.save(u);

        audit.log(actorId, "USER_CREATED", "user", saved.getId(),
                Map.of("mobile", PhoneUtil.mask(mobile), "permissions", names(saved.getPermissions())));
        return saved;
    }

    public Page<User> list(UserStatus status, String branchId, String q, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();
        if (status != null) {
            filters.add(Criteria.where("status").is(status));
        }
        if (branchId != null && !branchId.isBlank()) {
            filters.add(Criteria.where("branchId").is(branchId));
        }
        if (q != null && !q.isBlank()) {
            String regex = Pattern.quote(q.trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("name").regex(regex, "i"),
                    Criteria.where("mobile").regex(regex),
                    Criteria.where("email").regex(regex, "i")));
        }
        Query query = filters.isEmpty() ? new Query() : new Query(new Criteria().andOperator(filters));

        long total = mongo.count(Query.of(query).limit(-1).skip(-1), User.class);
        List<User> content = mongo.find(query.with(pageable), User.class);
        return PageableExecutionUtils.getPage(content, pageable, () -> total);
    }

    public User get(String id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    public List<User> findAllById(java.util.Collection<String> ids) {
        return ids.isEmpty() ? List.of() : repo.findAllById(ids);
    }

    public Optional<User> findById(String id) {
        return repo.findById(id);
    }

    public Optional<User> findActiveByMobile(String e164Mobile) {
        return repo.findByMobile(e164Mobile).filter(u -> u.getStatus() == UserStatus.ACTIVE);
    }

    public Optional<User> findActiveByEmail(String lowerCaseEmail) {
        return repo.findByEmail(lowerCaseEmail).filter(u -> u.getStatus() == UserStatus.ACTIVE);
    }

    /** Takes effect for the target user at their next token refresh (at most one access-token lifetime). */
    public User updatePermissions(String id, Set<Permission> permissions, String actorId) {
        if (id.equals(actorId)) {
            throw new BadRequestException("CANNOT_MODIFY_SELF", "You cannot change your own permissions");
        }
        get(id);
        List<String> names = names(permissions);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
                new Update().set("permissions", names).set("updatedAt", clock.instant()), User.class);
        audit.log(actorId, "USER_PERMISSIONS_UPDATED", "user", id, Map.of("permissions", names));
        return get(id);
    }

    public User block(String id, String actorId) {
        if (id.equals(actorId)) {
            throw new BadRequestException("CANNOT_MODIFY_SELF", "You cannot block yourself");
        }
        User u = get(id);
        if (u.getStatus() != UserStatus.BLOCKED) {
            setStatus(id, UserStatus.BLOCKED);
            events.publishEvent(new UserBlockedEvent(id));
            audit.log(actorId, "USER_BLOCKED", "user", id, Map.of());
        }
        return get(id);
    }

    public User unblock(String id, String actorId) {
        User u = get(id);
        if (u.getStatus() != UserStatus.ACTIVE) {
            setStatus(id, UserStatus.ACTIVE);
            audit.log(actorId, "USER_UNBLOCKED", "user", id, Map.of());
        }
        return get(id);
    }

    public long countByBranchId(String branchId) {
        return repo.countByBranchId(branchId);
    }

    /** ACTIVE users who opted in to the website, in the given branches. Callers must expose only public fields. */
    public List<User> findPublicAgents(java.util.Collection<String> branchIds) {
        if (branchIds == null || branchIds.isEmpty()) {
            return List.of();
        }
        Query query = Query.query(Criteria.where("status").is(UserStatus.ACTIVE)
                .and("agentProfile.showOnWebsite").is(true)
                .and("branchId").in(branchIds))
                .with(org.springframework.data.domain.Sort.by("name"));
        return mongo.find(query, User.class);
    }

    public User updateAgentProfile(String agentId, String branchId, AgentProfile profile, String actorId) {
        User u = get(agentId);
        if (branchId == null || !branchId.equals(u.getBranchId())) {
            throw new NotFoundException("Agent not found in this branch");
        }
        u.setAgentProfile(profile);
        u.setUpdatedAt(clock.instant());
        User saved = repo.save(u);
        audit.log(actorId, "AGENT_PROFILE_UPDATED", "user", agentId, Map.of("branchId", branchId));
        return saved;
    }

    public void touchLastLogin(String id) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
                new Update().set("lastLoginAt", clock.instant()), User.class);
    }

    private void setStatus(String id, UserStatus status) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
                new Update().set("status", status.name()).set("updatedAt", clock.instant()), User.class);
    }

    private static List<String> names(Set<Permission> permissions) {
        return permissions.stream().map(Permission::name).sorted().toList();
    }
}
