package com.sixdegrees.starter.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.sixdegrees.service.file.FileAccessTicketService;
import com.sixdegrees.service.file.FilePurpose;
import com.sixdegrees.starter.config.JwtProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class SignedFileTickets implements FileAccessTicketService {
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration ttl;
    private final Clock clock;

    @Autowired
    public SignedFileTickets(JwtProperties login,
                             @Value("${app.file.access-ticket-secret:}") String secret,
                             @Value("${app.file.access-ticket-ttl:30m}") Duration ttl) {
        this(login, secret, ttl, Clock.systemUTC());
    }

    SignedFileTickets(JwtProperties login, String secret, Duration ttl, Clock clock) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length == 0) {
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
        } else if (bytes.length < 32 || secret.equals(login.getSecret())) {
            throw new IllegalArgumentException("访问票据需要独立于登录令牌的密钥，至少 32 字节");
        }
        if (ttl.getSeconds() < 1) throw new IllegalArgumentException("访问票据有效期至少 1 秒");
        this.ttl = ttl;
        this.clock = clock;
        SecretKeySpec key = new SecretKeySpec(bytes, "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Override
    public Ticket issue(long viewerId, long fileId, FilePurpose purpose) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expires = now.plusSeconds(ttl.getSeconds());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now).expiresAt(expires)
                .claim("viewerId", viewerId).claim("fileId", fileId)
                .claim("purpose", purpose.getClaim()).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return new Ticket(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), expires);
    }

    @Override
    public long verify(String token, long fileId, FilePurpose purpose) {
        if (token == null || token.trim().isEmpty()) throw purpose.invalid();
        try {
            Jwt jwt = decoder.decode(token);
            Number viewer = jwt.getClaim("viewerId");
            Number file = jwt.getClaim("fileId");
            Instant now = clock.instant();
            if (viewer == null || viewer.longValue() <= 0 || file == null || file.longValue() != fileId
                    || !purpose.getClaim().equals(jwt.getClaim("purpose"))
                    || jwt.getIssuedAt() == null || jwt.getIssuedAt().isAfter(now)
                    || jwt.getExpiresAt() == null || !now.isBefore(jwt.getExpiresAt())) {
                throw purpose.invalid();
            }
            return viewer.longValue();
        } catch (JwtException | IllegalArgumentException | ClassCastException e) {
            throw purpose.invalid();
        }
    }
}
