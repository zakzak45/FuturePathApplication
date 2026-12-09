package com.futurepath.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AuthResponseDTO {

    private Long id;
    private String email;
    private String name;
    private String role;
    private Long studentId;
}
