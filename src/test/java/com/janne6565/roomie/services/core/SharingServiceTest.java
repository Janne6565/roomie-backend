package com.janne6565.roomie.services.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.entity.ApartmentEntity;
import com.janne6565.roomie.entity.ApartmentInviteEntity;
import com.janne6565.roomie.entity.ApartmentMemberEntity;
import com.janne6565.roomie.model.action.InviteSettingsAction;
import com.janne6565.roomie.model.core.AccessRole;
import com.janne6565.roomie.model.core.InviteStatus;
import com.janne6565.roomie.model.core.SharingDto;
import com.janne6565.roomie.model.exception.ApartmentFullException;
import com.janne6565.roomie.model.exception.InviteUnavailableException;
import com.janne6565.roomie.model.exception.OwnerCannotLeaveException;
import com.janne6565.roomie.model.exception.OwnerOnlyException;
import com.janne6565.roomie.repository.ApartmentInviteRepository;
import com.janne6565.roomie.repository.ApartmentMemberRepository;
import com.janne6565.roomie.repository.ApartmentRepository;
import com.janne6565.roomie.repository.UserRepository;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SharingServiceTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID GUEST = UUID.randomUUID();
    private static final UUID APARTMENT = UUID.randomUUID();
    private static final String TOKEN = "k7Q2m9faXXXXXXXX";
    private static final int MAX = 3;

    @Mock
    private ApartmentRepository apartmentRepository;

    @Mock
    private ApartmentMemberRepository memberRepository;

    @Mock
    private ApartmentInviteRepository inviteRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoomieMetrics metrics;

    private SharingService service;

    @BeforeEach
    void setUp() {
        RoomieProperties properties = new RoomieProperties("http://f", "http://f",
                new RoomieProperties.Jwt("x".repeat(40), Duration.ofMinutes(1), Duration.ofDays(1)),
                new RoomieProperties.Cookie(false), new RoomieProperties.RateLimit(1, 1),
                new RoomieProperties.Limits(2, 2048, MAX, Duration.ofDays(7)),
                new RoomieProperties.Ikea("s", "m", "c", "de", "de", "ua", 1),
                new RoomieProperties.PolyPizza("p", "", "static.poly.pizza"), Map.of());
        service = new SharingService(apartmentRepository, memberRepository, inviteRepository,
                new ApartmentPeople(memberRepository, userRepository), properties, metrics);
    }

    @Test
    void accept_joinsWithTheLinksRole() {
        givenInvite(invite(AccessRole.VIEWER, Instant.now().plus(Duration.ofDays(1)), null));

        assertThat(service.accept(TOKEN, GUEST).role()).isEqualTo(AccessRole.VIEWER);
        verify(memberRepository).save(any(ApartmentMemberEntity.class));
    }

    @Test
    void accept_isIdempotentForSomeoneWhoAlreadyHasAccess() {
        givenInvite(invite(AccessRole.EDITOR, null, Instant.now()));

        assertThat(service.accept(TOKEN, OWNER).role()).isEqualTo(AccessRole.OWNER);
        verify(memberRepository, never()).save(any());
    }

    @Test
    void accept_refusesAnExpiredLink() {
        givenInvite(invite(AccessRole.EDITOR, Instant.now().minusSeconds(1), null));

        assertThatThrownBy(() -> service.accept(TOKEN, GUEST))
                .isInstanceOf(InviteUnavailableException.class)
                .satisfies(ex -> assertThat(((InviteUnavailableException) ex).getCode()).isEqualTo("INVITE_EXPIRED"));
    }

    @Test
    void accept_refusesWhenTheApartmentIsFull() {
        givenInvite(invite(AccessRole.EDITOR, null, null));
        when(memberRepository.countByApartmentId(APARTMENT)).thenReturn((long) MAX - 1);

        assertThatThrownBy(() -> service.accept(TOKEN, GUEST)).isInstanceOf(ApartmentFullException.class);
    }

    @Test
    void preview_saysRevokedForADeletedApartment() {
        ApartmentEntity apartment = apartment();
        apartment.setDeleted(true);
        when(inviteRepository.findByToken(TOKEN)).thenReturn(Optional.of(invite(AccessRole.EDITOR, null, null)));
        when(apartmentRepository.findById(APARTMENT)).thenReturn(Optional.of(apartment));

        assertThat(service.preview(TOKEN, null)).satisfies(preview -> {
            assertThat(preview.status()).isEqualTo(InviteStatus.REVOKED);
            assertThat(preview.myRole()).isNull();
        });
    }

    @Test
    void createInvite_isForTheOwnerOnly() {
        when(apartmentRepository.findById(APARTMENT)).thenReturn(Optional.of(apartment()));
        when(memberRepository.findByApartmentIdAndUserId(APARTMENT, GUEST)).thenReturn(Optional.of(member(AccessRole.EDITOR)));

        assertThatThrownBy(() -> service.createInvite(GUEST, APARTMENT, new InviteSettingsAction(AccessRole.EDITOR, true)))
                .isInstanceOf(OwnerOnlyException.class);
    }

    @Test
    void createInvite_neverMintsASecondOwner() {
        when(apartmentRepository.findById(APARTMENT)).thenReturn(Optional.of(apartment()));
        when(inviteRepository.save(any())).thenAnswer(invocation -> {
            ApartmentInviteEntity saved = invocation.getArgument(0);
            when(inviteRepository.findFirstByApartmentIdAndRevokedAtIsNull(APARTMENT)).thenReturn(Optional.of(saved));
            return saved;
        });

        SharingDto sharing = service.createInvite(OWNER, APARTMENT, new InviteSettingsAction(AccessRole.OWNER, false));

        assertThat(sharing.invite()).satisfies(invite -> {
            assertThat(invite.role()).isEqualTo(AccessRole.EDITOR);
            assertThat(invite.expiresAt()).isNull();
            assertThat(invite.token()).hasSize(16);
        });
    }

    @Test
    void removeMember_letsAMemberLeave() {
        ApartmentMemberEntity me = member(AccessRole.VIEWER);
        when(apartmentRepository.findById(APARTMENT)).thenReturn(Optional.of(apartment()));
        when(memberRepository.findByApartmentIdAndUserId(APARTMENT, GUEST)).thenReturn(Optional.of(me));

        service.removeMember(GUEST, APARTMENT, GUEST);

        verify(memberRepository).delete(me);
        verify(metrics).sharing("left");
    }

    @Test
    void removeMember_keepsTheOwner() {
        when(apartmentRepository.findById(APARTMENT)).thenReturn(Optional.of(apartment()));

        assertThatThrownBy(() -> service.removeMember(OWNER, APARTMENT, OWNER)).isInstanceOf(OwnerCannotLeaveException.class);
    }

    @Test
    void removeMember_doesNotLetAMemberRemoveSomeoneElse() {
        when(apartmentRepository.findById(APARTMENT)).thenReturn(Optional.of(apartment()));
        when(memberRepository.findByApartmentIdAndUserId(APARTMENT, GUEST)).thenReturn(Optional.of(member(AccessRole.EDITOR)));

        assertThatThrownBy(() -> service.removeMember(GUEST, APARTMENT, UUID.randomUUID()))
                .isInstanceOf(OwnerOnlyException.class);
    }

    private void givenInvite(ApartmentInviteEntity invite) {
        when(inviteRepository.findByToken(TOKEN)).thenReturn(Optional.of(invite));
        when(apartmentRepository.findById(APARTMENT)).thenReturn(Optional.of(apartment()));
    }

    private static ApartmentInviteEntity invite(AccessRole role, Instant expiresAt, Instant revokedAt) {
        ApartmentInviteEntity invite = new ApartmentInviteEntity();
        invite.setId(UUID.randomUUID());
        invite.setApartmentId(APARTMENT);
        invite.setToken(TOKEN);
        invite.setRole(role);
        invite.setCreatedBy(OWNER);
        invite.setCreatedAt(Instant.now().minus(Duration.ofDays(1)));
        invite.setExpiresAt(expiresAt);
        invite.setRevokedAt(revokedAt);
        return invite;
    }

    private static ApartmentEntity apartment() {
        ApartmentEntity apartment = new ApartmentEntity();
        apartment.setId(APARTMENT);
        apartment.setOwnerId(OWNER);
        apartment.setName("Kastanienallee 12");
        apartment.setIcon("house");
        apartment.setCreatedAt(Instant.now());
        apartment.setUpdatedAt(Instant.now());
        return apartment;
    }

    private static ApartmentMemberEntity member(AccessRole role) {
        ApartmentMemberEntity member = new ApartmentMemberEntity();
        member.setId(UUID.randomUUID());
        member.setApartmentId(APARTMENT);
        member.setUserId(GUEST);
        member.setRole(role);
        member.setCreatedAt(Instant.now());
        return member;
    }
}
