package com.loanecommerce.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.auth.dto.OtpRequestBody;
import com.loanecommerce.auth.dto.OtpVerifyBody;
import com.loanecommerce.auth.dto.RefreshBody;
import com.loanecommerce.auth.dto.TokenResponse;
import com.loanecommerce.common.dto.MessageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** Public endpoints by design: they are how a user obtains a token, so no permission can be required. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth")
public class AuthController {

    private final OtpService otpService;
    private final AuthService authService;

    public AuthController(OtpService otpService, AuthService authService) {
        this.otpService = otpService;
        this.authService = authService;
    }

    @PostMapping("/otp/request")
    public ResponseEntity<MessageResponse> requestOtp(@Valid @RequestBody OtpRequestBody body,
            HttpServletRequest request) {
        otpService.requestOtp(body.identifier(), body.channel(), request.getRemoteAddr());
        // Identical for existing, unknown and blocked accounts.
        return ResponseEntity.ok(new MessageResponse("If the account exists, an OTP has been sent."));
    }

    @PostMapping("/otp/verify")
    public TokenResponse verifyOtp(@Valid @RequestBody OtpVerifyBody body, HttpServletRequest request) {
        return authService.verifyOtp(body.identifier(), body.otp(), request.getRemoteAddr());
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshBody body) {
        return authService.refresh(body.refreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshBody body) {
        authService.logout(body.refreshToken());
        return ResponseEntity.noContent().build();
    }
}
