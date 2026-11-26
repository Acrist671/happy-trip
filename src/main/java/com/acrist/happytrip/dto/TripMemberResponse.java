package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.TripMember;
import com.acrist.happytrip.data.TripRole;

import java.util.UUID;

public record TripMemberResponse(UUID userId, String displayName, TripRole role) {
    public static TripMemberResponse from(TripMember member){
        return new TripMemberResponse(
                member.getUser().getId(),
                member.getUser().getDisplayName(),
                member.getRole()
        );
    }
}
