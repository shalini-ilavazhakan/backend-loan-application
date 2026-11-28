package com.loanecommerce.auth;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.loanecommerce.user.UserBlockedEvent;

/** When a user is blocked, their refresh tokens are deleted so they cannot obtain new access tokens. */
@Component
class SessionRevocationListener {

    private final RefreshTokenStore refreshTokens;

    SessionRevocationListener(RefreshTokenStore refreshTokens) {
        this.refreshTokens = refreshTokens;
    }

    @EventListener
    void onUserBlocked(UserBlockedEvent event) {
        refreshTokens.revokeAllForUser(event.userId());
    }
}
