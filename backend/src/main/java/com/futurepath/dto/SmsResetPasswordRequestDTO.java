package com.futurepath.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SmsResetPasswordRequestDTO {

    @NotBlank(message = "Cellphone number is required")
    private String phoneNumber;

    @NotBlank(message = "SMS code is required")
    private String code;

    @NotBlank(message = "New password is required")
    private String newPassword;
}
