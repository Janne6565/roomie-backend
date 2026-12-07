package com.janne6565.roomie.services.auth;

import com.janne6565.roomie.entity.OAuthIdentityEntity;
import com.janne6565.roomie.entity.UserEntity;
import com.janne6565.roomie.model.core.UserDto;
import com.janne6565.roomie.model.exception.UnauthorizedException;
import com.janne6565.roomie.repository.OAuthIdentityRepository;
import com.janne6565.roomie.repository.UserRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository userRepository;
    private final OAuthIdentityRepository identityRepository;

    @Transactional(readOnly = true)
    public UserDto me(UUID userId) {
        UserEntity user = userRepository.findById(userId).orElseThrow(() -> new UnauthorizedException("Account gone"));
        return new UserDto(user.getId(), user.getEmail(), user.getDisplayName(), user.getPasswordHash() != null,
                identityRepository.findByUserId(userId).stream().map(OAuthIdentityEntity::getProvider).sorted().toList());
    }

    /** Removes the account and, by cascade, every synced apartment. Local copies stay on devices. */
    @Transactional
    public void delete(UUID userId) {
        userRepository.deleteById(userId);
    }
}
