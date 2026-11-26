package com.acrist.happytrip.controller;

import com.acrist.happytrip.dto.UserResponse;
import com.acrist.happytrip.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class MeController {

    private final UserService userService;

    @GetMapping
    public UserResponse get(Principal principal) {
        return UserResponse.from(
                userService.getCurrentUser(principal.getName())
        );
    }
}
