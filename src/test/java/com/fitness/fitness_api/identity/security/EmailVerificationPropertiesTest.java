package com.fitness.fitness_api.identity.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class EmailVerificationPropertiesTest {

    @Test
    void acceptsHttpsDeliveryAndLocalhostHttpForDevelopmentOnly() {
        EmailVerificationProperties https = new EmailVerificationProperties(
            Duration.ofHours(24), "no-reply@vigora.test",
            "https://app.vigora.test/verify-email", "smtp.vigora.test");
        EmailVerificationProperties localhost = new EmailVerificationProperties(
            Duration.ofHours(24), "no-reply@vigora.test",
            "http://localhost:8081/verify-email", "localhost");
        EmailVerificationProperties insecureRemote = new EmailVerificationProperties(
            Duration.ofHours(24), "no-reply@vigora.test",
            "http://app.vigora.test/verify-email", "smtp.vigora.test");

        assertTrue(https.hasDeliveryConfiguration());
        assertTrue(localhost.hasDeliveryConfiguration());
        assertFalse(insecureRemote.hasDeliveryConfiguration());
    }

    @Test
    void rejectsUrlWithCredentialsQueryOrFragment() {
        assertFalse(properties("https://user:pass@app.vigora.test/verify").hasDeliveryConfiguration());
        assertFalse(properties("https://app.vigora.test/verify?redirect=https://evil.test").hasDeliveryConfiguration());
        assertFalse(properties("https://app.vigora.test/verify#token").hasDeliveryConfiguration());
    }

    @Test
    void normalizesInvalidTokenLifetimesToTheSafeDefault() {
        EmailVerificationProperties tooShort = new EmailVerificationProperties(
            Duration.ofMinutes(1), "no-reply@vigora.test",
            "https://app.vigora.test/verify", "smtp.vigora.test");
        EmailVerificationProperties tooLong = new EmailVerificationProperties(
            Duration.ofDays(10), "no-reply@vigora.test",
            "https://app.vigora.test/verify", "smtp.vigora.test");

        assertEquals(Duration.ofHours(24), tooShort.tokenTtl());
        assertEquals(Duration.ofHours(24), tooLong.tokenTtl());
    }

    private EmailVerificationProperties properties(String url) {
        return new EmailVerificationProperties(Duration.ofHours(24),
            "no-reply@vigora.test", url, "smtp.vigora.test");
    }
}
