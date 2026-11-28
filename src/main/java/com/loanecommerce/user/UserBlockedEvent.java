package com.loanecommerce.user;

/** Published when a user is blocked, so the auth module can revoke that user's refresh tokens. */
public record UserBlockedEvent(String userId) {
}
