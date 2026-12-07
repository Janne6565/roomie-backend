package com.janne6565.roomie.services.core;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.entity.ApartmentEntity;
import com.janne6565.roomie.entity.ApartmentInviteEntity;
import com.janne6565.roomie.entity.ApartmentMemberEntity;
import com.janne6565.roomie.model.action.InviteSettingsAction;
import com.janne6565.roomie.model.core.AcceptedInviteDto;
import com.janne6565.roomie.model.core.AccessRole;
import com.janne6565.roomie.model.core.InviteDto;
import com.janne6565.roomie.model.core.InvitePreviewDto;
import com.janne6565.roomie.model.core.InviteStatus;
import com.janne6565.roomie.model.core.MemberDto;
import com.janne6565.roomie.model.core.SharingDto;
import com.janne6565.roomie.model.exception.ApartmentFullException;
import com.janne6565.roomie.model.exception.ApartmentNotFoundException;
import com.janne6565.roomie.model.exception.InviteNotFoundException;
import com.janne6565.roomie.model.exception.InviteUnavailableException;
import com.janne6565.roomie.model.exception.MemberNotFoundException;
import com.janne6565.roomie.model.exception.OwnerCannotLeaveException;
import com.janne6565.roomie.model.exception.OwnerOnlyException;
import com.janne6565.roomie.repository.ApartmentInviteRepository;
import com.janne6565.roomie.repository.ApartmentMemberRepository;
import com.janne6565.roomie.repository.ApartmentRepository;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Invite links and memberships. Roomie sends no mail, so a link is the only way in: the owner
 * copies it, the invitee opens it signed in and joins with the role the link carries.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SharingService {

    /** 12 random bytes: 16 URL-safe characters, far beyond guessing. */
    private static final int TOKEN_BYTES = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ApartmentRepository apartmentRepository;
    private final ApartmentMemberRepository memberRepository;
    private final ApartmentInviteRepository inviteRepository;
    private final ApartmentPeople people;
    private final RoomieProperties properties;
    private final RoomieMetrics metrics;

    @Transactional(readOnly = true)
    public SharingDto sharing(UUID userId, UUID apartmentId) {
        ApartmentEntity apartment = live(apartmentId);
        AccessRole role = people.roleOf(apartment, userId).orElseThrow(() -> new ApartmentNotFoundException(apartmentId));
        return sharing(apartment, role);
    }

    @Transactional
    public SharingDto createInvite(UUID userId, UUID apartmentId, InviteSettingsAction action) {
        ApartmentEntity apartment = owned(userId, apartmentId, "invite people");
        Instant now = Instant.now();
        inviteRepository.findFirstByApartmentIdAndRevokedAtIsNull(apartmentId).ifPresent(old -> old.setRevokedAt(now));
        ApartmentInviteEntity invite = new ApartmentInviteEntity();
        invite.setId(UUID.randomUUID());
        invite.setApartmentId(apartmentId);
        invite.setToken(newToken());
        invite.setRole(memberRole(action.role()));
        invite.setCreatedBy(userId);
        invite.setCreatedAt(now);
        invite.setExpiresAt(Boolean.TRUE.equals(action.expires()) ? now.plus(properties.limits().inviteTtl()) : null);
        inviteRepository.save(invite);
        metrics.sharing("invite-created");
        return sharing(apartment, AccessRole.OWNER);
    }

    /** Changes the live link in place, so a link already sent keeps working with the new settings. */
    @Transactional
    public SharingDto updateInvite(UUID userId, UUID apartmentId, InviteSettingsAction action) {
        ApartmentEntity apartment = owned(userId, apartmentId, "change the invite link");
        ApartmentInviteEntity invite = inviteRepository.findFirstByApartmentIdAndRevokedAtIsNull(apartmentId)
                .orElseThrow(InviteNotFoundException::new);
        invite.setRole(memberRole(action.role()));
        boolean expires = Boolean.TRUE.equals(action.expires());
        if (!expires) {
            invite.setExpiresAt(null);
        } else if (invite.getExpiresAt() == null) {
            invite.setExpiresAt(Instant.now().plus(properties.limits().inviteTtl()));
        }
        return sharing(apartment, AccessRole.OWNER);
    }

    @Transactional
    public SharingDto revokeInvite(UUID userId, UUID apartmentId) {
        ApartmentEntity apartment = owned(userId, apartmentId, "revoke the invite link");
        inviteRepository.findFirstByApartmentIdAndRevokedAtIsNull(apartmentId)
                .ifPresent(invite -> invite.setRevokedAt(Instant.now()));
        metrics.sharing("invite-revoked");
        return sharing(apartment, AccessRole.OWNER);
    }

    /** Undo for a revoke: brings the newest link back if nothing replaced it and it has not run out. */
    @Transactional
    public SharingDto restoreInvite(UUID userId, UUID apartmentId) {
        ApartmentEntity apartment = owned(userId, apartmentId, "restore the invite link");
        restorable(apartmentId).ifPresent(invite -> invite.setRevokedAt(null));
        return sharing(apartment, AccessRole.OWNER);
    }

    @Transactional
    public SharingDto changeRole(UUID userId, UUID apartmentId, UUID memberId, AccessRole role) {
        ApartmentEntity apartment = owned(userId, apartmentId, "change roles");
        ApartmentMemberEntity member = memberRepository.findByApartmentIdAndUserId(apartmentId, memberId)
                .orElseThrow(() -> new MemberNotFoundException(memberId));
        member.setRole(memberRole(role));
        return sharing(apartment, AccessRole.OWNER);
    }

    /** The owner removes someone, or a member removes themselves (leave). */
    @Transactional
    public void removeMember(UUID userId, UUID apartmentId, UUID memberId) {
        ApartmentEntity apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new ApartmentNotFoundException(apartmentId));
        AccessRole role = people.roleOf(apartment, userId).orElseThrow(() -> new ApartmentNotFoundException(apartmentId));
        if (memberId.equals(apartment.getOwnerId())) {
            throw new OwnerCannotLeaveException();
        }
        if (role != AccessRole.OWNER && !memberId.equals(userId)) {
            throw new OwnerOnlyException("remove people");
        }
        ApartmentMemberEntity member = memberRepository.findByApartmentIdAndUserId(apartmentId, memberId)
                .orElseThrow(() -> new MemberNotFoundException(memberId));
        memberRepository.delete(member);
        metrics.sharing(memberId.equals(userId) ? "left" : "removed");
        log.debug("Member {} left apartment {}", memberId, apartmentId);
    }

    @Transactional(readOnly = true)
    public InvitePreviewDto preview(String token, UUID userIdOrNull) {
        ApartmentInviteEntity invite = inviteRepository.findByToken(token).orElseThrow(InviteNotFoundException::new);
        ApartmentEntity apartment = apartmentRepository.findById(invite.getApartmentId())
                .orElseThrow(InviteNotFoundException::new);
        AccessRole myRole = userIdOrNull == null ? null : people.roleOf(apartment, userIdOrNull).orElse(null);
        ApartmentPeople.Directory directory = people.load(List.of(apartment));
        return new InvitePreviewDto(status(invite, apartment), apartment.getId(), apartment.getName(), apartment.getIcon(),
                apartment.getAreaSquareMetres(), apartment.getRoomCount(), invite.getRole(),
                directory.person(apartment.getOwnerId()), invite.getCreatedAt(), invite.getExpiresAt(),
                properties.limits().maxMembersPerApartment(), myRole);
    }

    /** Idempotent: someone who already has access keeps their role and is simply sent in. */
    @Transactional
    public AcceptedInviteDto accept(String token, UUID userId) {
        ApartmentInviteEntity invite = inviteRepository.findByToken(token).orElseThrow(InviteNotFoundException::new);
        ApartmentEntity apartment = apartmentRepository.findById(invite.getApartmentId())
                .orElseThrow(InviteNotFoundException::new);
        Optional<AccessRole> existing = people.roleOf(apartment, userId);
        if (existing.isPresent()) {
            return new AcceptedInviteDto(apartment.getId(), existing.get());
        }
        InviteStatus status = status(invite, apartment);
        if (status == InviteStatus.FULL) {
            throw new ApartmentFullException(properties.limits().maxMembersPerApartment());
        }
        if (status != InviteStatus.ACTIVE) {
            throw new InviteUnavailableException(status);
        }
        ApartmentMemberEntity member = new ApartmentMemberEntity();
        member.setId(UUID.randomUUID());
        member.setApartmentId(apartment.getId());
        member.setUserId(userId);
        member.setRole(invite.getRole());
        member.setCreatedAt(Instant.now());
        memberRepository.save(member);
        metrics.sharing("joined");
        return new AcceptedInviteDto(apartment.getId(), invite.getRole());
    }

    private InviteStatus status(ApartmentInviteEntity invite, ApartmentEntity apartment) {
        if (invite.getRevokedAt() != null || apartment.isDeleted()) {
            return InviteStatus.REVOKED;
        }
        if (invite.expiredAt(Instant.now())) {
            return InviteStatus.EXPIRED;
        }
        // The owner is one of the people the limit counts.
        if (memberRepository.countByApartmentId(apartment.getId()) + 1 >= properties.limits().maxMembersPerApartment()) {
            return InviteStatus.FULL;
        }
        return InviteStatus.ACTIVE;
    }

    private SharingDto sharing(ApartmentEntity apartment, AccessRole role) {
        ApartmentPeople.Directory directory = people.load(List.of(apartment));
        List<MemberDto> members = new ArrayList<>();
        members.add(member(directory, apartment.getOwnerId(), AccessRole.OWNER, apartment.getCreatedAt()));
        directory.membersOf(apartment.getId()).stream()
                .sorted((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()))
                .forEach(m -> members.add(member(directory, m.getUserId(), m.getRole(), m.getCreatedAt())));
        boolean owner = role == AccessRole.OWNER;
        InviteDto invite = owner
                ? inviteRepository.findFirstByApartmentIdAndRevokedAtIsNull(apartment.getId())
                        .map(i -> new InviteDto(i.getToken(), i.getRole(), i.getCreatedAt(), i.getExpiresAt()))
                        .orElse(null)
                : null;
        boolean restorable = owner && invite == null && restorable(apartment.getId()).isPresent();
        return new SharingDto(apartment.getId(), role, members, invite, restorable,
                properties.limits().maxMembersPerApartment());
    }

    private static MemberDto member(ApartmentPeople.Directory directory, UUID userId, AccessRole role, Instant since) {
        return directory.user(userId)
                .map(u -> new MemberDto(userId, u.getDisplayName(), u.getEmail(), role, since))
                .orElseGet(() -> new MemberDto(userId, ApartmentPeople.UNKNOWN_NAME, "", role, since));
    }

    private Optional<ApartmentInviteEntity> restorable(UUID apartmentId) {
        return inviteRepository.findFirstByApartmentIdOrderByCreatedAtDesc(apartmentId)
                .filter(i -> i.getRevokedAt() != null && !i.expiredAt(Instant.now()));
    }

    private ApartmentEntity live(UUID apartmentId) {
        return apartmentRepository.findById(apartmentId)
                .filter(a -> !a.isDeleted())
                .orElseThrow(() -> new ApartmentNotFoundException(apartmentId));
    }

    private ApartmentEntity owned(UUID userId, UUID apartmentId, String action) {
        ApartmentEntity apartment = live(apartmentId);
        AccessRole role = people.roleOf(apartment, userId).orElseThrow(() -> new ApartmentNotFoundException(apartmentId));
        if (role != AccessRole.OWNER) {
            throw new OwnerOnlyException(action);
        }
        return apartment;
    }

    /** Members are editors or viewers; nobody joins as a second owner. */
    private static AccessRole memberRole(AccessRole requested) {
        return requested == AccessRole.VIEWER ? AccessRole.VIEWER : AccessRole.EDITOR;
    }

    private static String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
