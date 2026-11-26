package com.acrist.happytrip.service;

import com.acrist.happytrip.data.*;
import com.acrist.happytrip.exception.AppException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.repository.TripInvitationRepository;
import com.acrist.happytrip.repository.TripMemberRepository;
import com.acrist.happytrip.repository.TripRepository;
import com.acrist.happytrip.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TripInvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration LIFETIME = Duration.ofDays(7);

    private final TripInvitationRepository tripInvitationRepository;
    private final TripMemberRepository tripMemberRepository;
    private final UserRepository userRepository;
    private final TripRepository tripRepository;

    @Transactional
    public CreatedInvitation create(String email, UUID tripId){
        lockTrip(tripId);
        TripMember member = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new  NotFoundException("Поездка не найдена"));

        if (member.getRole() != TripRole.ORGANIZER){
            throw new AppException(
                    "Отправлять приглашения могут только организаторы",
                    HttpStatus.FORBIDDEN
            );
        }

        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);

        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        Instant expiredAt = Instant.now().plus(LIFETIME);
        TripInvitation tripInvitation = tripInvitationRepository
                .save(new TripInvitation(member.getTrip(), hash(token), expiredAt));

        return new CreatedInvitation(tripInvitation.getId(), token, expiredAt);
    }

    @Transactional(readOnly = true)
    public InvitationPreview preview(String token){
        TripInvitation invitation = tripInvitationRepository
                .findByTokenHash(hash(token))
                .filter(value -> value.isActiveAt(Instant.now()))
                .orElseThrow(() -> new NotFoundException("Приглашение не найдено или истекло"));

        Trip trip = invitation.getTrip();

        return new InvitationPreview(
                trip.getTitle(),
                trip.getCity(),
                trip.getStartDate(),
                trip.getEndDate()
        );
    }

    @Transactional
    public UUID accept(String token, String email){
        String tokenHash = hash(token);
        UUID tripId = tripInvitationRepository.findTripIdByTokenHash(tokenHash)
                .orElseThrow(() -> new NotFoundException("Приглашение не найдено или истекло"));
        Trip trip = lockTrip(tripId);

        tripInvitationRepository.findByTokenHash(tokenHash)
                .filter(value -> value.isActiveAt(Instant.now()))
                .orElseThrow(() -> new NotFoundException("Приглашение не найдено или истекло"));

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));

        if (!tripMemberRepository.existsByTrip_IdAndUser_Id(trip.getId(), user.getId())){
            tripMemberRepository.save(new TripMember(trip, user, TripRole.PARTICIPANT));
        }

        return trip.getId();
    }

    @Transactional
    public void revoke(UUID tripId, UUID invitationId, String email){
        lockTrip(tripId);
        TripMember member = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));

        if (member.getRole() != TripRole.ORGANIZER){
            throw new AppException(
                    "Приглашение может отозвать только организатор",
                    HttpStatus.FORBIDDEN
            );
        }

        TripInvitation invitation = tripInvitationRepository.findById(invitationId)
                .filter(value -> value.getTrip().getId().equals(tripId))
                .orElseThrow(() -> new NotFoundException("Приглашение не найдено"));

        if (invitation.getRevokedAt() == null){
            invitation.revoke(Instant.now());
        }
    }

    private Trip lockTrip(UUID tripId) {
        return tripRepository.findByIdForUpdate(tripId)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));
    }

    private static String hash(String token){
        try{
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalArgumentException("SHA-256 не доступен", e);
        }
    }

    public record CreatedInvitation(UUID id, String token, Instant expiresAt){}

    public record InvitationPreview(
            String title,
            String city,
            LocalDate startDate,
            LocalDate endDate
    ){}
}
