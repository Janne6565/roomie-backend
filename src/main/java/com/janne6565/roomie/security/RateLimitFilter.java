package com.janne6565.roomie.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.janne6565.roomie.configuration.RoomieProperties;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-IP quotas on the open endpoints. Password guesses get a tight bucket. The IKEA proxy gets a
 * looser one: it is open to signed-out planners, and every miss costs a request to IKEA.
 */
@Slf4j
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Pattern PASSWORD_PATHS =
            Pattern.compile("^/api/v1/auth/(login|register)$");
    private static final Pattern INVITE_LOOKUP = Pattern.compile("^/api/v1/(ikea|polypizza)/.*$");

    private final Cache<String, Bucket> passwordBuckets = newCache();
    private final Cache<String, Bucket> lookupBuckets = newCache();
    private final int passwordAttemptsPerHour;
    private final int lookupsPerHour;

    public RateLimitFilter(RoomieProperties properties) {
        this.passwordAttemptsPerHour = properties.rateLimit().authAttemptsPerHour();
        this.lookupsPerHour = properties.rateLimit().ikeaRequestsPerHour();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !PASSWORD_PATHS.matcher(path).matches() && !INVITE_LOOKUP.matcher(path).matches();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String client = clientAddress(request);
        boolean passwordPath = PASSWORD_PATHS.matcher(request.getRequestURI()).matches();
        Cache<String, Bucket> cache = passwordPath ? passwordBuckets : lookupBuckets;
        int perHour = passwordPath ? passwordAttemptsPerHour : lookupsPerHour;
        Bucket bucket = cache.get(client, unused -> Bucket.builder()
                .addLimit(limit -> limit.capacity(perHour).refillGreedy(perHour, Duration.ofHours(1)))
                .build());

        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
            return;
        }
        log.warn("Rate limit hit by {} on {}", client, request.getRequestURI());
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("""
                {"type":"about:blank","title":"Too Many Requests","status":429,"code":"RATE_LIMITED",\
                "detail":"Too many attempts. Wait a while before trying again."}""");
    }

    private static Cache<String, Bucket> newCache() {
        return Caffeine.newBuilder().maximumSize(50_000).expireAfterAccess(Duration.ofHours(1)).build();
    }

    /** Traefik overwrites X-Forwarded-For, so it is trustworthy for traffic that came through it. */
    private static String clientAddress(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) {
            return request.getRemoteAddr();
        }
        int comma = forwarded.indexOf(',');
        return (comma < 0 ? forwarded : forwarded.substring(0, comma)).trim();
    }
}
