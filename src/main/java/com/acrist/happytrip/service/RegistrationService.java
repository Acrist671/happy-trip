package com.acrist.happytrip.service;

import com.acrist.happytrip.data.User;
import com.acrist.happytrip.dto.RegisterRequest;
import com.acrist.happytrip.exception.EmailAlreadyExistException;
import com.acrist.happytrip.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User register(RegisterRequest request){
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistException();
        }

        User user = new User(
                email,
                passwordEncoder.encode(request.password()),
                request.displayName().trim()
        );

        return userRepository.save(user);
    }
}
