package com.algotrade.auth.controller;

import java.security.Principal;
import java.util.Map;

import org.apache.catalina.connector.Response;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.algotrade.auth.dto.AuthenticationRequest;
import com.algotrade.auth.dto.AuthenticationResponse;
import com.algotrade.auth.dto.RegisterRequest;
import com.algotrade.auth.dto.UserProfileResponse;
import com.algotrade.auth.security.CookieUtil;
import com.algotrade.auth.service.AuthService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;



@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor 
public class AuthController {
    
    private final AuthService authService;
    private final CookieUtil cookieUtil;

    @PostMapping("/register")
    public ResponseEntity<AuthenticationResponse> register(
        @Valid @RequestBody RegisterRequest request
    ) {
        return ResponseEntity.ok(authService.register(request));
    }

    // @PostMapping("/authenticate")
    // public ResponseEntity<AuthenticationResponse> authenticate(
    //     @RequestBody AuthenticationRequest request
    // ) {
        
    //     return ResponseEntity.ok(authService.authenticate(request));
    // }

    @PostMapping("/authenticate")
    public ResponseEntity<Map<String , String >> authenticate(@RequestBody AuthenticationRequest request , HttpServletResponse response) {
        String token = authService.authenticate(request);
        cookieUtil.createCookie(response , token , 86400);
        return ResponseEntity.ok(Map.of("message" , "Login successful"));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String , String>> logout(HttpServletResponse response) {

       cookieUtil.clearCookie(response);
       return ResponseEntity.ok(Map.of("message" ,"Logout successful"));
        
        
    }
    
    

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentUser(
            Principal principal
            
        ) {
        return ResponseEntity.ok(authService.getCurrentUser(
            principal.getName()));
    }
    
    

}
