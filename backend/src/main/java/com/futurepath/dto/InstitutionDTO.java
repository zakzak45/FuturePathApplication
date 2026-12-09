package com.futurepath.dto;

import com.futurepath.entity.Institution;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstitutionDTO {
    
    private Long id;
    private String name;
    private Institution.InstitutionType type;
}
