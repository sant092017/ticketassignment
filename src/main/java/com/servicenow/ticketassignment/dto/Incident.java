package com.servicenow.ticketassignment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class Incident {

    private String sys_id;
    private String number;

    private String assigned_to;
    private String assignment_group;
}

