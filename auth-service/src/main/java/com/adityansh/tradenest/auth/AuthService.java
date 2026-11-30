package com.adityansh.tradenest.auth;

import com.adityansh.tradenest.auth.dto.AuthResponse;
import com.adityansh.tradenest.auth.dto.LoginRequest;
import com.adityansh.tradenest.auth.dto.RegisterRequest;
import com.adityansh.tradenest.auth.dto.UserResponse;
import com.adityansh.tradenest.common.web.ApiException;
import com.adityansh.tradenest.common.web.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginRateLimiter limiter;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, LoginRateLimiter limiter) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.limiter = limiter;
        this.dummyHash = encoder.encode("not-a-real-password");
    }

    public AuthResponse register(RegisterRequest r) {
        String username = r.username().trim().toLowerCase(Locale.ROOT);
        if (users.findByUsername(username).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "That username is already taken");
        }
        User u = new User();
        u.setUsername(username);
        u.setPassword(encoder.encode(r.password()));
        u.setName(r.name() == null || r.name().isBlank() ? username : r.name().trim());
        u.setRole("USER");
        try {
            u = users.save(u);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "That username is already taken");
        }
        return tokenFor(u);
    }

    public AuthResponse login(LoginRequest r, String clientIp) {
        String username = r.username().trim().toLowerCase(Locale.ROOT);
        limiter.check(username, clientIp);

        User u = users.findByUsername(username).orElse(null);
        // always run one BCrypt comparison so timing does not reveal whether the user exists
        boolean ok = encoder.matches(r.password(), u == null ? dummyHash : u.getPassword()) && u != null;
        if (!ok) {
            limiter.recordFailure(username, clientIp);
            throw ApiException.unauthorized("Invalid username or password");
        }
        limiter.reset(username);
        return tokenFor(u);
    }

    public UserResponse profile(Long userId) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Account no longer exists. Please log in again."));
        return new UserResponse(u.getId(), u.getUsername(), u.getName(), u.getRole());
    }

    private AuthResponse tokenFor(User u) {
        Instant exp = jwt.expiryFromNow();
        String token = jwt.issue(u.getId(), u.getUsername(), u.getRole(), exp);
        return new AuthResponse(token, exp, u.getId(), u.getUsername(), u.getName(), u.getRole());
    }
}
