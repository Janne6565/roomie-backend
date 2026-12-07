package com.janne6565.roomie.services.auth;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.entity.UserEntity;
import com.janne6565.roomie.model.core.TokenType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Mints and validates the app's own tokens. Access tokens carry name and email so the client can
 * show who is signed in without a round trip; refresh tokens carry only what minting needs.
 */
@Service
public class JwtService {

    private static final String CLAIM_TOKEN_TYPE = "tokenType";
    private static final String CLAIM_TOKEN_VERSION = "tokenVersion";
    private static final String CLAIM_NAME = "name";
    private static final String CLAIM_EMAIL = "email";

    private final SecretKey key;
    private final RoomieProperties.Jwt properties;

    public JwtService(RoomieProperties properties) {
        this.properties = properties.jwt();
        this.key = Keys.hmacShaKeyFor(this.properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String issueAccessToken(UserEntity user) {
        return base(user, TokenType.ACCESS, properties.accessTokenTtl())
                .claim(CLAIM_NAME, user.getDisplayName())
                .claim(CLAIM_EMAIL, user.getEmail())
                .compact();
    }

    public String issueRefreshToken(UserEntity user) {
        return base(user, TokenType.REFRESH, properties.refreshTokenTtl()).compact();
    }

    public Duration refreshTokenTtl() {
        return properties.refreshTokenTtl();
    }

    /** Empty for anything that fails to parse, is expired, or is of the wrong type. */
    public Optional<ParsedToken> parse(String token, TokenType expected) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!expected.name().equals(claims.get(CLAIM_TOKEN_TYPE, String.class))) {
                return Optional.empty();
            }
            Integer version = claims.get(CLAIM_TOKEN_VERSION, Integer.class);
            return Optional.of(new ParsedToken(UUID.fromString(claims.getSubject()), version == null ? -1 : version));
        } catch (JwtException | IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }

    private JwtBuilder base(UserEntity user, TokenType type, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim(CLAIM_TOKEN_TYPE, type.name())
                .claim(CLAIM_TOKEN_VERSION, user.getTokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key);
    }

    public record ParsedToken(UUID userId, int tokenVersion) {}
}
