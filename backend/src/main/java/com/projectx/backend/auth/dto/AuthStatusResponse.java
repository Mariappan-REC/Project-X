package com.projectx.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthStatusResponse {

    private boolean authenticated;

    private String email;

    private String role;

    private String message;

    private String error;

    private Boolean locked;

    private Integer remainingAttempts;

    private Instant timestamp;
}
