package com.futurepath.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class AuthResponseDTO {

    private Long id;
    private String email;
    private String name;
    private String role;
    private Long studentId;
    private String accessToken;
    private LocalDateTime expiresAt;
    private boolean verificationRequired;
    private String message;

    public static AuthResponseDTO verificationPending(String email, String message) {
        return new AuthResponseDTO(null, email, null, null, null, null, null, true, message);
    }
}
