package com.algotrade.auth.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.algotrade.auth.dto.AuthenticationRequest;
import com.algotrade.auth.dto.AuthenticationResponse;
import com.algotrade.auth.dto.RegisterRequest;
import com.algotrade.auth.dto.UserProfileResponse;
import com.algotrade.auth.entity.Role;
import com.algotrade.auth.entity.User;
import com.algotrade.auth.repository.UserRepository;
import com.algotrade.auth.security.JwtService;

import lombok.RequiredArgsConstructor;


@Service 
@RequiredArgsConstructor 
public class AuthService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public AuthenticationResponse register(RegisterRequest request) {
        // 1.Check If user already exists
        if (repository.findByEmail(request.getEmail()).isPresent()) {
            throw new RuntimeException("Email already in use!");
        }
        
        // 2.Build the new User entity
        var user = User.builder()
            .firstname(request.getFirstname())
            .lastname(request.getLastname())
            .email(request.getEmail())
            .password(passwordEncoder.encode(request.getPassword()))
            // Hash the password !
            .phoneNumber(request.getPhoneNumber())
            .dateOfBirth(request.getDateOfBirth())
            .annualIncome(request.getAnnualIncome())
            .role(Role.USER)
            .build();

        // 2. Svae to database
        repository.save(user);

        var jwtToken = jwtService.generateToken(user);

        return AuthenticationResponse.builder()
            .token(jwtToken)
            .build();


    }

    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        // 1.Authenticate the suer (checks email & password hash)
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        // 2.If we reach here , credentials are valid. Load the user.
        var user = repository.findByEmail(request.getEmail())
            .orElseThrow();


        var jwtToken = jwtService.generateToken(user);

        return AuthenticationResponse.builder()
            .token(jwtToken)
            .build();
    }

    public UserProfileResponse getCurrentUser(String email) {
        var user = repository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("User not found"));

        return UserProfileResponse.builder()
            .id(user.getId())
            .firstname(user.getFirstname())
            .lastname(user.getLastname())
            .email(user.getEmail())
            .phoneNumber(user.getPhoneNumber())
            .dateOfBirth(user.getDateOfBirth())
            .annualIncome(user.getAnnualIncome())
            .role(user.getRole())
            .build();
    }


        

    
}
