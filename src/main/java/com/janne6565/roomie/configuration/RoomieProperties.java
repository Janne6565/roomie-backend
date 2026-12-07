package com.janne6565.roomie.configuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Every app-specific setting, bound and validated once at startup. */
@Validated
@ConfigurationProperties(prefix = "roomie")
public record RoomieProperties(
        @NotBlank String frontendUrl,
        @NotBlank String publicApiUrl,
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Cookie cookie,
        @Valid @NotNull RateLimit rateLimit,
        @Valid @NotNull Limits limits,
        @Valid @NotNull Ikea ikea,
        @Valid @NotNull PolyPizza polyPizza,
        Map<String, OAuthProvider> oauth) {

    public record Jwt(@NotBlank String secret, @NotNull Duration accessTokenTtl, @NotNull Duration refreshTokenTtl) {}

    public record Cookie(boolean secure) {}

    public record RateLimit(@Min(1) int authAttemptsPerHour, @Min(1) int ikeaRequestsPerHour) {}

    /** {@code maxMembersPerApartment} counts the owner too. */
    public record Limits(
            @Min(1) int maxApartmentsPerUser,
            @Min(1024) int maxDocumentBytes,
            @Min(1) int maxMembersPerApartment,
            @NotNull Duration inviteTtl) {}

    /**
     * IKEA's own web endpoints, as their product pages use them. {@code clientId} is the public
     * id IKEA's website sends with every model request, not a credential.
     */
    public record Ikea(
            @NotBlank String searchUrl,
            @NotBlank String modelApiUrl,
            /** Bearer token for the model API; blank turns 3D models off. */
            String modelApiToken,
            @NotBlank String country,
            @NotBlank String language,
            @NotBlank String userAgent,
            @Min(1) int modelCacheMegabytes) {}

    /** One social sign-in provider. It is offered only when both client id and secret are set. */
    public record OAuthProvider(
            String displayName,
            String clientId,
            String clientSecret,
            String authorizationUri,
            String tokenUri,
            String userInfoUri,
            String emailsUri,
            String scope) {

        public boolean configured() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
    }

    /**
     * Poly Pizza's search API, for free low-poly furniture. {@code apiKey} is a real credential and
     * comes from a secret; while it is blank the catalogue answers 503 and the tab says so.
     */
    public record PolyPizza(@NotBlank String apiUrl, String apiKey, @NotBlank String modelHost) {

        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
