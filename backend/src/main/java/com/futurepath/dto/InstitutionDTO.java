package com.futurepath.dto;

import com.futurepath.entity.Institution;
import com.futurepath.entity.ApsMarkBand;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstitutionDTO {
    
    private Long id;
    private String name;
    private String code;
    private Institution.InstitutionType type;
    private String officialAdmissionsUrl;
    private boolean apsRulesVerified;
    private Instant admissionsSourceCheckedAt;
    private String admissionsSourceStatus;
    private String admissionsSourceMessage;
    private Integer apsSubjectsToCount;
    private Boolean lifeOrientationCounts;
    private List<ApsMarkBand> apsMarkBands;
}
