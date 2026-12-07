package com.janne6565.roomie.repository;

import com.janne6565.roomie.entity.UserEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByCreatedAtAfter(Instant since);

    long countByLastSeenAtAfter(Instant since);
}
