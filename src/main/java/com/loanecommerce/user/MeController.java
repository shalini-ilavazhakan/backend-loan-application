package com.loanecommerce.user;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.security.SecurityUtils;
import com.loanecommerce.user.dto.UserResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/me")
@Tag(name = "Current user")
public class MeController {

    private final UserService users;

    public MeController(UserService users) {
        this.users = users;
    }

    /** Any logged-in user can read their own profile (the only endpoint that needs no specific permission). */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public UserResponse me() {
        return UserResponse.from(users.get(SecurityUtils.currentUserId()));
    }
}
