package com.adityansh.tradenest.analytics.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public record WhatIfRequest(
        @Valid @Size(max = 20) List<LegRequest> trades,
        @DecimalMin("-60") @DecimalMax("60") Double marketShockPct,
        @Size(max = 10) Map<String, Double> sectorShockPct,
        @Min(1) @Max(126) Integer horizonDays) {

    public record LegRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9&.-]{1,20}$", message = "invalid symbol") String symbol,
            @NotBlank @Pattern(regexp = "(?i)BUY|SELL", message = "must be BUY or SELL") String side,
            @Min(1) @Max(100000) int quantity) {
    }
}
