package com.loanecommerce.audit;

import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.dto.PageResponse;
import com.loanecommerce.common.util.PageUtil;

import io.swagger.v3.oas.annotations.tags.Tag;

/** Read-only audit trail, newest first. There is no audit permission in the spec, so USER_MANAGE guards it. */
@RestController
@RequestMapping("/api/admin/audit-logs")
@Tag(name = "Audit (admin)")
public class AuditController {

    private final AuditService audit;

    public AuditController(AuditService audit) {
        this.audit = audit;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public PageResponse<AuditLog> list(
            @RequestParam(required = false) String entity,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) String actorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageUtil.of(page, size, Sort.by(Sort.Direction.DESC, "at"));
        return PageResponse.from(audit.search(entity, entityId, actorId, pageable), a -> a);
    }
}
