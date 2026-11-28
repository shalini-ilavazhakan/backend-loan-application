package com.loanecommerce.user;

/** Public-facing contact details of a loan agent. Distinct from the user's private login mobile/email. */
public record AgentProfile(
        String designation,
        String publicMobile,
        String publicEmail,
        String whatsapp,
        String photoUrl,
        boolean showOnWebsite) {
}
