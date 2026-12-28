package com.courtconnect.auth;

import com.courtconnect.auth.dto.AuthResponse;
import com.courtconnect.auth.dto.LoginRequest;
import com.courtconnect.auth.dto.RegisterRequest;
import com.courtconnect.exception.ApiException;
import com.courtconnect.user.User;
import com.courtconnect.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, LoginRateLimiter rateLimiter) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.dummyHash = passwordEncoder.encode("dummy");
    }

    public AuthResponse register(RegisterRequest request) {
        if (request.getPassword().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw ApiException.badRequest("Password is too long");
        }
        String email = request.getEmail().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(request.getUsername())) {
            throw ApiException.conflict("Username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Email is already registered");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPosition(request.getPosition());
        user.setHeightCm(request.getHeightCm());
        userRepository.save(user);

        return tokenFor(user);
    }

    public AuthResponse login(LoginRequest request, String address) {
        rateLimiter.checkAllowed(request.getUsername(), address);

        Optional<User> user = findForLogin(request.getUsername());
        // Always check a hash, so response time does not reveal whether the user exists
        boolean passwordMatches = passwordEncoder.matches(
                request.getPassword(), user.map(User::getPassword).orElse(dummyHash));

        if (user.isEmpty() || !passwordMatches) {
            rateLimiter.recordFailure(request.getUsername(), address);
            throw ApiException.unauthorized("Invalid username or password");
        }

        rateLimiter.reset(request.getUsername(), address);
        return tokenFor(user.get());
    }

    /**
     * Ignores case, like registration does. If older accounts differ only in case, the name must match exactly.
     * One query either way, so response time does not reveal whether the user exists.
     */
    private Optional<User> findForLogin(String username) {
        List<User> users = userRepository.findAllByUsernameIgnoreCase(username);
        return users.size() == 1
                ? Optional.of(users.getFirst())
                : users.stream().filter(user -> user.getUsername().equals(username)).findFirst();
    }

    private AuthResponse tokenFor(User user) {
        return new AuthResponse(jwtService.generateToken(user.getUsername()), user.getUsername());
    }
}
