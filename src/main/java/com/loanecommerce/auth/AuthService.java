package com.loanecommerce.auth;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.loanecommerce.auth.dto.TokenResponse;
import com.loanecommerce.common.exception.UnauthorizedException;
import com.loanecommerce.user.Permission;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserService;
import com.loanecommerce.user.UserStatus;
import com.loanecommerce.user.dto.UserResponse;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final OtpService otpService;
    private final UserService users;
    private final RefreshTokenStore refreshTokens;
    private final JwtService jwt;

    public AuthService(OtpService otpService, UserService users, RefreshTokenStore refreshTokens, JwtService jwt) {
        this.otpService = otpService;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.jwt = jwt;
    }

    public TokenResponse verifyOtp(String identifier, String otp, String ip) {
        String id = otpService.verifyOtp(identifier, otp, ip);
        Optional<User> found = id.contains("@") ? users.findActiveByEmail(id) : users.findActiveByMobile(id);
        // A user blocked after the OTP was issued gets the same error as a wrong OTP.
        User user = found.orElseThrow(OtpService::invalidOtp);
        users.touchLastLogin(user.getId());
        log.info("Login success userId={}", user.getId());
        return issueTokens(user);
    }

    /**
     * Rotates the refresh token. The user is re-read from the database, so permission changes and blocks
     * take effect here at the latest.
     */
    public TokenResponse refresh(String rawRefreshToken) {
        RefreshToken token = refreshTokens.consume(rawRefreshToken)
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired refresh token"));
        User user = users.findById(token.userId())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> {
                    refreshTokens.revokeAllForUser(token.userId());
                    return new UnauthorizedException("Invalid or expired refresh token");
                });
        return issueTokens(user);
    }

    /** Revokes the refresh token. The current access token stays valid until it expires (max 30 minutes). */
    public void logout(String rawRefreshToken) {
        refreshTokens.revoke(rawRefreshToken);
    }

    private TokenResponse issueTokens(User user) {
        String access = jwt.createAccessToken(user.getId(), user.getPermissions().stream().map(Permission::name).toList());
        String refresh = refreshTokens.issue(user.getId());
        return new TokenResponse(access, refresh, "Bearer", jwt.accessTokenSeconds(), UserResponse.from(user));
    }
}
