package com.loanecommerce.user;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.dto.PageResponse;
import com.loanecommerce.common.security.SecurityUtils;
import com.loanecommerce.user.dto.CreateUserRequest;
import com.loanecommerce.user.dto.UpdatePermissionsRequest;
import com.loanecommerce.user.dto.UserResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/users")
@Tag(name = "Users (admin)")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) {
        User created = users.create(new CreateUserCommand(req.name(), req.mobile(), req.email(),
                req.permissions(), null, null), SecurityUtils.currentUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(created));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public PageResponse<UserResponse> list(
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String branchId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(users.list(status, branchId, q, pageable), UserResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public UserResponse get(@PathVariable String id) {
        return UserResponse.from(users.get(id));
    }

    @PutMapping("/{id}/permissions")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public UserResponse updatePermissions(@PathVariable String id, @Valid @RequestBody UpdatePermissionsRequest req) {
        return UserResponse.from(users.updatePermissions(id, req.permissions(), SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/block")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public UserResponse block(@PathVariable String id) {
        return UserResponse.from(users.block(id, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/unblock")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public UserResponse unblock(@PathVariable String id) {
        return UserResponse.from(users.unblock(id, SecurityUtils.currentUserId()));
    }
}
