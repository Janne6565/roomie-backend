package com.janne6565.roomie.repository;

import com.janne6565.roomie.entity.ApartmentMemberEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApartmentMemberRepository extends JpaRepository<ApartmentMemberEntity, UUID> {

    List<ApartmentMemberEntity> findByUserId(UUID userId);

    List<ApartmentMemberEntity> findByApartmentIdOrderByCreatedAtAsc(UUID apartmentId);

    List<ApartmentMemberEntity> findByApartmentIdIn(Collection<UUID> apartmentIds);

    Optional<ApartmentMemberEntity> findByApartmentIdAndUserId(UUID apartmentId, UUID userId);

    long countByApartmentId(UUID apartmentId);
}
