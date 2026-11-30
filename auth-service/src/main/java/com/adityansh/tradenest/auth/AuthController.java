package com.adityansh.tradenest.auth;

import com.adityansh.tradenest.auth.dto.AuthResponse;
import com.adityansh.tradenest.auth.dto.LoginRequest;
import com.adityansh.tradenest.auth.dto.RegisterRequest;
import com.adityansh.tradenest.auth.dto.UserResponse;
import com.adityansh.tradenest.common.web.AuthUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/api/auth/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @PostMapping("/api/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return service.login(request, clientIp(http));
    }

    @GetMapping("/api/me")
    public UserResponse me(@AuthenticationPrincipal AuthUser me) {
        return service.profile(me.id());
    }

    /** The gateway overwrites X-Forwarded-For with the real client address. */
    private String clientIp(HttpServletRequest http) {
        String xff = http.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return http.getRemoteAddr();
    }
}
