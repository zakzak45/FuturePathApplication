package com.futurepath.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class OpportunityPageDTO {
    private List<ApplicationOpportunityDTO> items = new ArrayList<>();
    private int page;
    private int size;
    private long total;
}
