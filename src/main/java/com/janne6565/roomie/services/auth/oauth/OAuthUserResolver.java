package com.janne6565.roomie.services.auth.oauth;

import com.janne6565.roomie.entity.OAuthIdentityEntity;
import com.janne6565.roomie.entity.UserEntity;
import com.janne6565.roomie.model.exception.UnauthorizedException;
import com.janne6565.roomie.repository.OAuthIdentityRepository;
import com.janne6565.roomie.repository.UserRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Maps a provider identity to a local account. A known identity signs into its account; an unknown
 * one with a verified email joins the account holding that email; anything else gets a new
 * account. Its own bean so the transaction is real (the OAuth service must not self-invoke it).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OAuthUserResolver {

    private final OAuthIdentityRepository identityRepository;
    private final UserRepository userRepository;

    @Transactional
    public UserEntity resolve(ExternalIdentity identity) {
        return identityRepository.findByProviderAndSubject(identity.provider(), identity.subject())
                .map(OAuthIdentityEntity::getUser)
                .map(user -> {
                    user.setLastSeenAt(Instant.now());
                    return user;
                })
                .orElseGet(() -> link(identity));
    }

    private UserEntity link(ExternalIdentity identity) {
        if (identity.email() == null || identity.email().isBlank()) {
            throw new UnauthorizedException("The provider shared no email address");
        }
        String email = identity.email().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user != null && !identity.emailVerified()) {
            // Joining an existing account on an address the provider has not verified would let
            // anyone who types that address at the provider take the account over.
            throw new UnauthorizedException("Unverified email belongs to an existing account");
        }
        if (user == null) {
            user = new UserEntity();
            user.setId(UUID.randomUUID());
            user.setEmail(email);
            user.setDisplayName(displayName(identity, email));
            user.setCreatedAt(Instant.now());
            user = userRepository.save(user);
            log.debug("Created user {} from {}", user.getId(), identity.provider());
        }
        OAuthIdentityEntity link = new OAuthIdentityEntity();
        link.setId(UUID.randomUUID());
        link.setUser(user);
        link.setProvider(identity.provider());
        link.setSubject(identity.subject());
        link.setCreatedAt(Instant.now());
        identityRepository.save(link);
        user.setLastSeenAt(Instant.now());
        return user;
    }

    private static String displayName(ExternalIdentity identity, String email) {
        if (identity.name() != null && !identity.name().isBlank()) {
            return identity.name().trim();
        }
        return email.substring(0, Math.max(1, email.indexOf('@')));
    }
}
