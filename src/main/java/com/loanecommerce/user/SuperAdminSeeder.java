package com.loanecommerce.user;

import java.time.Clock;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.common.util.EmailUtil;
import com.loanecommerce.common.util.PhoneUtil;

/**
 * Seeds the super admin from environment variables at startup. If the account already exists it is kept
 * ACTIVE and given every permission (so newly added permission codes reach the super admin).
 */
@Component
@Order(1)
public class SuperAdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminSeeder.class);

    private final UserRepository repo;
    private final AppProperties props;
    private final Clock clock;
    private final AuditService audit;

    public SuperAdminSeeder(UserRepository repo, AppProperties props, Clock clock, AuditService audit) {
        this.repo = repo;
        this.props = props;
        this.clock = clock;
        this.audit = audit;
    }

    @Override
    public void run(ApplicationArguments args) {
        AppProperties.SuperAdmin cfg = props.superAdmin();
        String mobile = PhoneUtil.normalize(cfg.mobile()); // fails startup on an invalid SUPER_ADMIN_MOBILE
        String email = EmailUtil.normalizeOptional(cfg.email());
        Set<Permission> all = EnumSet.allOf(Permission.class);

        Optional<User> existing = repo.findByMobile(mobile);
        if (existing.isEmpty()) {
            User u = new User();
            u.setName(cfg.name());
            u.setMobile(mobile);
            u.setEmail(email);
            u.setStatus(UserStatus.ACTIVE);
            u.setPermissions(all);
            var now = clock.instant();
            u.setCreatedAt(now);
            u.setUpdatedAt(now);
            User saved = repo.save(u);
            audit.log("system", "SUPER_ADMIN_SEEDED", "user", saved.getId(), Map.of());
            log.info("Seeded super admin {}", PhoneUtil.mask(mobile));
            return;
        }

        User u = existing.get();
        if (u.getStatus() != UserStatus.ACTIVE || !u.getPermissions().containsAll(all)) {
            u.setStatus(UserStatus.ACTIVE);
            u.setPermissions(all);
            u.setUpdatedAt(clock.instant());
            repo.save(u);
            log.info("Super admin {} restored to ACTIVE with all permissions", PhoneUtil.mask(mobile));
        }
    }
}
