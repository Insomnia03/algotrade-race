package com.algotrade.auth.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.algotrade.auth.entity.Role;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder 
@AllArgsConstructor 
@NoArgsConstructor 
public class UserProfileResponse {

    private UUID id;
    private String firstname;
    private String lastname;
    private String email;
    private String phoneNumber;
    private LocalDate dateOfBirth;
    private Double annualIncome;
    private Role role;
    
}
