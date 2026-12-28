package com.sixdegrees.starter.security;

import com.sixdegrees.sdk.exception.FileOperationException;
import com.sixdegrees.service.file.FilePurpose;
import com.sixdegrees.starter.config.JwtProperties;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SignedFileTicketsTest {
    @Test
    void strictExpiryAndKeySeparation() {
        JwtProperties login = new JwtProperties();
        String secret = "unit-test-only-ticket-key-32-characters";
        Duration ttl = Duration.ofSeconds(10);
        Clock now = Clock.fixed(Instant.now(), ZoneOffset.UTC);
        SignedFileTickets issuer = new SignedFileTickets(login, secret, ttl, now);
        SignedFileTickets later = new SignedFileTickets(login, secret, ttl, Clock.offset(now, ttl));
        for (FilePurpose purpose : FilePurpose.values()) {
            String token = issuer.issue(7, 8, purpose).getValue();
            assertThat(issuer.verify(token, 8, purpose)).isEqualTo(7);
            assertThatThrownBy(() -> later.verify(token, 8, purpose)).isInstanceOf(FileOperationException.class);
        }
        login.setSecret(secret);
        assertThatThrownBy(() -> new SignedFileTickets(login, secret, ttl)).isInstanceOf(IllegalArgumentException.class);
    }
}
