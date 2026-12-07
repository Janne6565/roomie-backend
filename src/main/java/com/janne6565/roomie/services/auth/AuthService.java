package com.janne6565.roomie.services.auth;

import com.janne6565.roomie.entity.UserEntity;
import com.janne6565.roomie.model.action.LoginAction;
import com.janne6565.roomie.model.action.RegisterAction;
import com.janne6565.roomie.model.core.TokenType;
import com.janne6565.roomie.model.exception.EmailTakenException;
import com.janne6565.roomie.model.exception.InvalidCredentialsException;
import com.janne6565.roomie.model.exception.UnauthorizedException;
import com.janne6565.roomie.repository.UserRepository;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RoomieMetrics metrics;

    /** Compared against when the email is unknown, so both paths cost one bcrypt check. */
    private volatile String dummyHash;

    @Transactional
    public IssuedTokens register(RegisterAction action) {
        String email = normaliseEmail(action.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            metrics.signIn("password-register", false);
            throw new EmailTakenException();
        }
        UserEntity user = newUser(email, displayNameOr(action.displayName(), email));
        user.setPasswordHash(passwordEncoder.encode(action.password()));
        userRepository.save(user);
        log.debug("Registered user {}", user.getId());
        metrics.signIn("password-register", true);
        return issue(user);
    }

    @Transactional
    public IssuedTokens login(LoginAction action) {
        UserEntity user = userRepository.findByEmailIgnoreCase(normaliseEmail(action.email())).orElse(null);
        String hash = user == null || user.getPasswordHash() == null ? dummyHash() : user.getPasswordHash();
        boolean matches = passwordEncoder.matches(action.password(), hash);
        if (user == null || user.getPasswordHash() == null || !matches) {
            metrics.signIn("password", false);
            throw new InvalidCredentialsException();
        }
        metrics.signIn("password", true);
        return issue(user);
    }

    @Transactional
    public String refresh(String refreshToken) {
        if (refreshToken == null) {
            throw new UnauthorizedException("No session");
        }
        JwtService.ParsedToken token = jwtService.parse(refreshToken, TokenType.REFRESH)
                .orElseThrow(() -> new UnauthorizedException("Session expired"));
        UserEntity user = userRepository.findById(token.userId())
                .filter(found -> found.getTokenVersion() == token.tokenVersion())
                .orElseThrow(() -> new UnauthorizedException("Session ended"));
        user.setLastSeenAt(Instant.now());
        return jwtService.issueAccessToken(user);
    }

    /** Ends every session of this user on every device. */
    @Transactional
    public void signOutEverywhere(UUID userId) {
        userRepository.findById(userId).ifPresent(user -> user.setTokenVersion(user.getTokenVersion() + 1));
    }

    private String dummyHash() {
        if (dummyHash == null) {
            dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
        }
        return dummyHash;
    }

    public IssuedTokens issue(UserEntity user) {
        user.setLastSeenAt(Instant.now());
        return new IssuedTokens(jwtService.issueAccessToken(user), jwtService.issueRefreshToken(user));
    }

    static UserEntity newUser(String email, String displayName) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setDisplayName(displayName);
        user.setCreatedAt(Instant.now());
        return user;
    }

    static String normaliseEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    static String displayNameOr(String displayName, String email) {
        if (displayName != null && !displayName.isBlank()) {
            return displayName.trim();
        }
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : email;
    }
}
