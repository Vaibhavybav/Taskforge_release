package com.taskforge.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/auth")
public class AuthController {
    private static final long TOKEN_LIFETIME_SECONDS = 3600;

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwtEncoder;

    public AuthController(UserRepository users, PasswordEncoder passwords, JwtEncoder jwtEncoder) {
        this.users = users;
        this.passwords = passwords;
        this.jwtEncoder = jwtEncoder;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody Registration request) {
        if (users.existsByUsernameIgnoreCase(request.username()) || users.existsByEmailIgnoreCase(request.email())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        User user = users.save(new User(request.username().trim(), request.email().trim().toLowerCase(),
                request.displayName().trim(), passwords.encode(request.password())));
        return ResponseEntity.status(HttpStatus.CREATED).body(issueToken(user));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody Login request) {
        String login = request.usernameOrEmail().trim();
        User user = users.findByUsernameIgnoreCaseOrEmailIgnoreCase(login, login).orElse(null);
        if (user == null || user.passwordHash() == null || !passwords.matches(request.password(), user.passwordHash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(issueToken(user));
    }

    private AuthResponse issueToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("taskforge")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(TOKEN_LIFETIME_SECONDS))
                .subject(user.getId().toString())
                .claim("scope", "user")
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                org.springframework.security.oauth2.jwt.JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthResponse(token, "Bearer", TOKEN_LIFETIME_SECONDS,
                new UserView(user.getId().toString(), user.getUsername(), user.getDisplayName()));
    }

    public record Registration(
            @NotBlank @Size(max = 80) String username,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 120) String displayName,
            @NotBlank @Size(min = 12, max = 72) String password) {}

    public record Login(@NotBlank String usernameOrEmail, @NotBlank String password) {}
    public record UserView(String id, String username, String displayName) {}
    public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserView user) {}
}
