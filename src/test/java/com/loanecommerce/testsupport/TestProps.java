package com.loanecommerce.testsupport;

import java.util.List;

import com.loanecommerce.common.config.AppProperties;

public final class TestProps {

    public static final String SECRET = "test-secret-test-secret-test-secret-123456";

    private TestProps() {
    }

    public static AppProperties defaults() {
        return new AppProperties(
                new AppProperties.Cors(List.of("http://localhost:3000")),
                new AppProperties.Jwt(SECRET, 30, 7, "loan-ecommerce"),
                new AppProperties.Otp(6, 5, 5, 30, 10, 5, 30, 60),
                new AppProperties.Sms("2factor", "", "", "", ""),
                new AppProperties.Email("", ""),
                new AppProperties.Storage("", "product-images", 5_242_880L),
                new AppProperties.SuperAdmin("Super Admin", "9188285343", "shalu8122000@gmail.com"));
    }

    public static AppProperties withJwtSecret(String secret) {
        AppProperties d = defaults();
        return new AppProperties(d.cors(), new AppProperties.Jwt(secret, 30, 7, "loan-ecommerce"), d.otp(), d.sms(),
                d.email(), d.storage(), d.superAdmin());
    }
}
