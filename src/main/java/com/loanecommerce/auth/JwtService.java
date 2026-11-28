package com.loanecommerce.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.loanecommerce.common.config.AppProperties;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Issues and validates short-lived access tokens (HS256) carrying the userId and permission list. */
@Service
public class JwtService {

    public record ParsedToken(String userId, List<String> permissions) {
    }

    private static final String TYPE_CLAIM = "typ";
    private static final String TYPE_ACCESS = "access";
    private static final String PERMISSIONS_CLAIM = "perms";

    private final AppProperties.Jwt cfg;
    private final Clock clock;
    private final SecretKey key;

    public JwtService(AppProperties props, Clock clock) {
        this.cfg = props.jwt();
        this.clock = clock;
        byte[] secret = cfg.secret() == null ? new byte[0] : cfg.secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes long");
        }
        this.key = Keys.hmacShaKeyFor(secret);
    }

    public String createAccessToken(String userId, Collection<String> permissions) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer(cfg.issuer())
                .subject(userId)
                .claim(TYPE_CLAIM, TYPE_ACCESS)
                .claim(PERMISSIONS_CLAIM, List.copyOf(permissions))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(cfg.accessTokenMinutes()))))
                .signWith(key)
                .compact();
    }

    /** Empty for any invalid, expired, tampered or wrong-type token. */
    public Optional<ParsedToken> parseAccessToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(cfg.issuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            if (!TYPE_ACCESS.equals(claims.get(TYPE_CLAIM, String.class)) || claims.getSubject() == null) {
                return Optional.empty();
            }
            List<?> raw = claims.get(PERMISSIONS_CLAIM, List.class);
            List<String> permissions = raw == null ? List.of() : raw.stream().map(String::valueOf).toList();
            return Optional.of(new ParsedToken(claims.getSubject(), permissions));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public long accessTokenSeconds() {
        return Duration.ofMinutes(cfg.accessTokenMinutes()).getSeconds();
    }
}
