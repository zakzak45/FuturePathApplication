package com.futurepath.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SmsForgotPasswordRequestDTO {

    @NotBlank(message = "Cellphone number is required")
    private String phoneNumber;
}
