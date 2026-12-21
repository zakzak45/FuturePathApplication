package com.futurepath.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegistrationRequestDTO {

    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 128, message = "Password must be at least 8 characters")
    private String password;

    @NotBlank(message = "Identity document type is required")
    private String identityDocumentType;

    @NotBlank(message = "ID or passport number is required")
    private String idNumber;

    @NotBlank(message = "Phone number is required")
    private String phoneNumber;

    private String schoolName;
    private String gradeLevel;
    private String province;
    private String residentialAddress;
    private String guardianName;
    private String guardianPhone;
}
