package com.loanecommerce.common.security;

/** The authenticated principal placed in the SecurityContext by the JWT filter. Permissions are the authorities. */
public record AuthPrincipal(String userId) {
}
