package com.janne6565.roomie.services.core;

import com.janne6565.roomie.entity.ApartmentEntity;
import com.janne6565.roomie.entity.ApartmentMemberEntity;
import com.janne6565.roomie.entity.UserEntity;
import com.janne6565.roomie.model.core.AccessRole;
import com.janne6565.roomie.model.core.PersonDto;
import com.janne6565.roomie.repository.ApartmentMemberRepository;
import com.janne6565.roomie.repository.UserRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Who may do what with an apartment, and the names to show for them. Loads in batches so the list
 * endpoint costs three queries however many apartments it returns.
 */
@Component
@RequiredArgsConstructor
public class ApartmentPeople {

    /** Shown for an account that has since been deleted. */
    static final String UNKNOWN_NAME = "Someone";

    private final ApartmentMemberRepository memberRepository;
    private final UserRepository userRepository;

    public Optional<AccessRole> roleOf(ApartmentEntity apartment, UUID userId) {
        if (apartment.getOwnerId().equals(userId)) {
            return Optional.of(AccessRole.OWNER);
        }
        return memberRepository.findByApartmentIdAndUserId(apartment.getId(), userId).map(ApartmentMemberEntity::getRole);
    }

    public Directory load(Collection<ApartmentEntity> apartments) {
        List<UUID> ids = apartments.stream().map(ApartmentEntity::getId).toList();
        Map<UUID, List<ApartmentMemberEntity>> members = ids.isEmpty()
                ? Map.of()
                : memberRepository.findByApartmentIdIn(ids).stream()
                        .collect(Collectors.groupingBy(ApartmentMemberEntity::getApartmentId));
        Set<UUID> userIds = new HashSet<>();
        for (ApartmentEntity apartment : apartments) {
            userIds.add(apartment.getOwnerId());
            if (apartment.getUpdatedBy() != null) {
                userIds.add(apartment.getUpdatedBy());
            }
        }
        members.values().forEach(list -> list.forEach(m -> userIds.add(m.getUserId())));
        Map<UUID, UserEntity> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
        return new Directory(members, users);
    }

    /** One batch of memberships and accounts, read-only. */
    public record Directory(Map<UUID, List<ApartmentMemberEntity>> members, Map<UUID, UserEntity> users) {

        public List<ApartmentMemberEntity> membersOf(UUID apartmentId) {
            return members.getOrDefault(apartmentId, List.of());
        }

        public PersonDto person(UUID userId) {
            UserEntity user = users.get(userId);
            return new PersonDto(userId, user == null ? UNKNOWN_NAME : user.getDisplayName());
        }

        public Optional<UserEntity> user(UUID userId) {
            return Optional.ofNullable(users.get(userId));
        }

        public AccessRole roleOf(ApartmentEntity apartment, UUID userId) {
            if (apartment.getOwnerId().equals(userId)) {
                return AccessRole.OWNER;
            }
            return membersOf(apartment.getId()).stream()
                    .filter(m -> m.getUserId().equals(userId))
                    .map(ApartmentMemberEntity::getRole)
                    .findFirst()
                    .orElseThrow();
        }

        /** Owner first, then members in the order they joined. */
        public List<PersonDto> people(ApartmentEntity apartment) {
            List<PersonDto> people = new ArrayList<>();
            people.add(person(apartment.getOwnerId()));
            membersOf(apartment.getId()).stream()
                    .sorted((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()))
                    .forEach(m -> people.add(person(m.getUserId())));
            return people;
        }
    }
}
