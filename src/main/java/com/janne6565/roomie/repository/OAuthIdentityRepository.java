package com.janne6565.roomie.repository;

import com.janne6565.roomie.entity.OAuthIdentityEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentityEntity, UUID> {

    Optional<OAuthIdentityEntity> findByProviderAndSubject(String provider, String subject);

    List<OAuthIdentityEntity> findByUserId(UUID userId);
}
