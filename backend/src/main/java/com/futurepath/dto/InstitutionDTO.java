package com.futurepath.dto;

import com.futurepath.entity.Institution;
import com.futurepath.entity.ApsMarkBand;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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
    private String province;
    private String websiteUrl;
    private String registrationSourceUrl;
    private boolean registrationVerified;
    private boolean apsRulesVerified;
    private Instant admissionsSourceCheckedAt;
    private String admissionsSourceStatus;
    private String admissionsSourceMessage;
    private Integer apsSubjectsToCount;
    private Boolean lifeOrientationCounts;
    private List<ApsMarkBand> apsMarkBands;
    private String applicationUrl;
    private LocalDate applicationOpeningDate;
    private LocalDate applicationClosingDate;
    private LocalTime applicationClosingTime;
    private Integer academicYear;
    private Instant applicationDatesUpdatedAt;
    private boolean applicationDatesVerified;
    private String applicationDatesSourceUrl;
    private Instant applicationDatesVerifiedAt;
}
