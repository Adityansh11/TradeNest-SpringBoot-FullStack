package com.adityansh.tradenest.auth.dto;

import java.time.Instant;

public record AuthResponse(String token, Instant expiresAt, Long userId, String username, String name, String role) {
}
