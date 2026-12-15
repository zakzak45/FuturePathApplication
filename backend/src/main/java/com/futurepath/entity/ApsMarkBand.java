package com.futurepath.entity;

import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApsMarkBand {
    private Integer minimumMark;
    private Integer maximumMark;
    private Integer points;
}
