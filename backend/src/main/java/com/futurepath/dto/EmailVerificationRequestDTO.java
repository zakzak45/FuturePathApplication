package com.futurepath.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class EmailVerificationRequestDTO {

    @NotBlank(message = "Verification token is required")
    @Size(max = 256, message = "Verification token is invalid")
    private String token;
}
