package com.adityansh.tradenest.trading.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record TradeRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9&.-]{1,20}$", message = "invalid symbol") String symbol,
        @Min(1) @Max(100000) int quantity) {
}
