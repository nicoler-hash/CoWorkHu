package com.coworkhub.security;

import com.coworkhub.persistence.entity.Role;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Issues signed JWTs (HS256) that carry the username, the role and the member id. */
@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final Clock utcClock;
    private final long expirationMinutes;

    public JwtService(JwtEncoder encoder,
                      @Qualifier("utcClock") Clock utcClock,
                      @Value("${app.jwt.expiration-minutes:60}") long expirationMinutes) {
        this.encoder = encoder;
        this.utcClock = utcClock;
        this.expirationMinutes = expirationMinutes;
    }

    public String generate(String username, Role role, Long memberId) {
        Instant now = utcClock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(username)
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(expirationMinutes)))
                .claim("role", role.name());
        if (memberId != null) {
            claims.claim("memberId", memberId);
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    public long getExpirationSeconds() {
        return expirationMinutes * 60;
    }
}
