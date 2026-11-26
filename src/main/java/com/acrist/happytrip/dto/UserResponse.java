package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.User;

import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String displayName
) {
    static public UserResponse from(User user){
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName());
    }
}
