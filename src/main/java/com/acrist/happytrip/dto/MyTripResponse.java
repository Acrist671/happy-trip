package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.Trip;
import com.acrist.happytrip.data.TripMember;
import com.acrist.happytrip.data.TripRole;

public record MyTripResponse(
        TripResponse trip,
        TripRole role
) {
    public static MyTripResponse from(TripMember member) {
        return new MyTripResponse(TripResponse
                .from(member.getTrip()), member.getRole());
    }
}
