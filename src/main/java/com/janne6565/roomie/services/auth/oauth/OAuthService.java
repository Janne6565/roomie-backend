package com.janne6565.roomie.services.auth.oauth;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.entity.UserEntity;
import com.janne6565.roomie.model.core.AuthProviderDto;
import com.janne6565.roomie.model.exception.BadGatewayException;
import com.janne6565.roomie.model.exception.UnauthorizedException;
import com.janne6565.roomie.model.exception.UnknownProviderException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Hand-rolled authorization-code flow for Google (OpenID Connect) and GitHub (plain OAuth 2).
 * The provider only proves who signed in; the session is the app's own JWT pair afterwards. Not
 * transactional itself: it wraps remote calls and must not hold a connection across them.
 */
@Slf4j
@Service
public class OAuthService {

    public static final String GOOGLE = "google";
    public static final String GITHUB = "github";

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<Map<String, Object>>> JSON_LIST = new ParameterizedTypeReference<>() {};
    private static final int STATE_BYTES = 32;
    private static final String USER_AGENT = "Roomie";

    private final RoomieProperties properties;
    private final RestClient restClient;
    private final OAuthUserResolver userResolver;
    private final SecureRandom random = new SecureRandom();

    public OAuthService(RoomieProperties properties, RestClient oAuthRestClient, OAuthUserResolver userResolver) {
        this.properties = properties;
        this.restClient = oAuthRestClient;
        this.userResolver = userResolver;
    }

    public List<AuthProviderDto> availableProviders() {
        if (properties.oauth() == null) {
            return List.of();
        }
        return properties.oauth().entrySet().stream()
                .filter(entry -> entry.getValue().configured())
                .map(entry -> new AuthProviderDto(entry.getKey(), entry.getValue().displayName()))
                .sorted((a, b) -> a.id().compareTo(b.id()))
                .toList();
    }

    public String newState() {
        byte[] bytes = new byte[STATE_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String authorizationUrl(String provider, String state) {
        RoomieProperties.OAuthProvider config = config(provider);
        return config.authorizationUri()
                + "?client_id=" + encode(config.clientId())
                + "&redirect_uri=" + encode(callbackUri(provider))
                + "&response_type=code"
                + "&scope=" + encode(config.scope())
                + "&state=" + encode(state)
                + (GOOGLE.equals(provider) ? "&prompt=select_account" : "");
    }

    /** Validates the state against the cookie, exchanges the code and resolves the account. */
    public UserEntity handleCallback(String provider, String code, String state, String cookieState) {
        RoomieProperties.OAuthProvider config = config(provider);
        if (state == null || cookieState == null
                || !MessageDigest.isEqual(state.getBytes(StandardCharsets.UTF_8), cookieState.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("OAuth state does not match this browser");
        }
        if (code == null || code.isBlank()) {
            throw new UnauthorizedException("Missing authorization code");
        }
        String accessToken = exchangeCode(provider, config, code);
        ExternalIdentity identity = GITHUB.equals(provider)
                ? gitHubIdentity(config, accessToken)
                : oidcIdentity(provider, config, accessToken);
        return userResolver.resolve(identity);
    }

    private ExternalIdentity oidcIdentity(String provider, RoomieProperties.OAuthProvider config, String accessToken) {
        Map<String, Object> info = getJson(config.userInfoUri(), accessToken, JSON_MAP);
        String subject = string(info.get("sub"));
        if (subject == null) {
            throw new BadGatewayException("Userinfo without subject");
        }
        return new ExternalIdentity(provider, subject, string(info.get("email")),
                Boolean.TRUE.equals(info.get("email_verified")) || "true".equals(string(info.get("email_verified"))),
                string(info.get("name")));
    }

    private ExternalIdentity gitHubIdentity(RoomieProperties.OAuthProvider config, String accessToken) {
        Map<String, Object> user = getJson(config.userInfoUri(), accessToken, JSON_MAP);
        String subject = string(user.get("id"));
        if (subject == null) {
            throw new BadGatewayException("GitHub user without id");
        }
        // The profile email is optional and unverified; the emails endpoint says which is primary
        // and verified.
        List<Map<String, Object>> emails = getJson(config.emailsUri(), accessToken, JSON_LIST);
        Map<String, Object> primary = emails.stream()
                .filter(entry -> Boolean.TRUE.equals(entry.get("primary")))
                .findFirst()
                .orElse(emails.isEmpty() ? Map.of() : emails.getFirst());
        String name = string(user.get("name"));
        return new ExternalIdentity(GITHUB, subject, string(primary.get("email")),
                Boolean.TRUE.equals(primary.get("verified")),
                name != null ? name : string(user.get("login")));
    }

    private String exchangeCode(String provider, RoomieProperties.OAuthProvider config, String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", callbackUri(provider));
        form.add("client_id", config.clientId());
        form.add("client_secret", config.clientSecret());
        try {
            Map<String, Object> response = restClient.post()
                    .uri(config.tokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .header("User-Agent", USER_AGENT)
                    .body(form)
                    .retrieve()
                    .body(JSON_MAP);
            if (response == null || response.get("access_token") == null) {
                // GitHub answers 200 with {"error": ...} for a bad code.
                throw new BadGatewayException("Token exchange with " + provider + " returned no access token: "
                        + (response == null ? "empty" : response.get("error")));
            }
            return String.valueOf(response.get("access_token"));
        } catch (RestClientException ex) {
            log.error("Token exchange with {} failed", provider, ex);
            throw new BadGatewayException("Token exchange failed");
        }
    }

    private <T> T getJson(String uri, String accessToken, ParameterizedTypeReference<T> type) {
        try {
            T body = restClient.get()
                    .uri(uri)
                    .header("Authorization", "Bearer " + accessToken)
                    .header("User-Agent", USER_AGENT)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(type);
            if (body == null) {
                throw new BadGatewayException("Empty response from " + uri);
            }
            return body;
        } catch (RestClientException ex) {
            log.error("Request to {} failed", uri, ex);
            throw new BadGatewayException("Provider request failed");
        }
    }

    public String callbackUri(String provider) {
        return properties.publicApiUrl() + "/api/v1/auth/oauth/" + provider + "/callback";
    }

    private RoomieProperties.OAuthProvider config(String provider) {
        RoomieProperties.OAuthProvider config = properties.oauth() == null ? null : properties.oauth().get(provider);
        if (config == null || !config.configured()) {
            throw new UnknownProviderException(provider);
        }
        return config;
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
