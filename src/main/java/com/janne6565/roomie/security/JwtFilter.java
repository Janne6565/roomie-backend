package com.janne6565.roomie.security;

import com.janne6565.roomie.model.core.TokenType;
import com.janne6565.roomie.repository.UserRepository;
import com.janne6565.roomie.services.auth.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resolves {@code Authorization: Bearer} into a user. Only access tokens count, and only while
 * their version matches the account's, so a "sign out everywhere" ends every session at once.
 */
@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER)) {
            jwtService.parse(header.substring(BEARER.length()), TokenType.ACCESS)
                    .filter(token -> userRepository.findById(token.userId())
                            .map(user -> user.getTokenVersion() == token.tokenVersion())
                            .orElse(false))
                    .ifPresent(token -> SecurityContextHolder.getContext()
                            .setAuthentication(new RoomieAuthentication(token.userId())));
        }
        chain.doFilter(request, response);
    }
}
