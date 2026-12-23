package com.courtconnect.auth;

import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/** Turns an "Authorization: Bearer ..." header into an authenticated user, for both HTTP and WebSocket. */
@Component
@RequiredArgsConstructor
public class TokenAuthenticator {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    /** @throws BadCredentialsException if the token is missing, invalid, expired or its user is gone */
    public UsernamePasswordAuthenticationToken authenticate(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(PREFIX)) {
            throw new BadCredentialsException("Missing bearer token");
        }
        try {
            String username = jwtService.extractUsername(authorizationHeader.substring(PREFIX.length()));
            UserDetails user = userDetailsService.loadUserByUsername(username);
            return new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException ex) {
            throw new BadCredentialsException("Invalid or expired token", ex);
        }
    }
}
