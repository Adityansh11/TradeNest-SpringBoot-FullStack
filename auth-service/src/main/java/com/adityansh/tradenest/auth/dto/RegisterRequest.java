package com.adityansh.tradenest.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_]{3,30}$", message = "must be 3-30 letters, numbers or underscores") String username,
        @NotBlank @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$", message = "must be 8-72 characters with at least one letter and one number") String password,
        @Size(max = 60) String name) {
}
