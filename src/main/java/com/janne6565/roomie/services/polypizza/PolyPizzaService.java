package com.janne6565.roomie.services.polypizza;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.model.core.PolyPizzaModelDto;
import com.janne6565.roomie.model.core.PolyPizzaSearchDto;
import com.janne6565.roomie.model.exception.BadGatewayException;
import com.janne6565.roomie.model.exception.PolyPizzaDisabledException;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Search proxy for Poly Pizza's free models, limited to its Furniture & Decor category. The key
 * stays on the server; model files are public on Poly Pizza's CDN and load in the browser directly.
 * Only CC0 and plain CC-BY models are passed on: ND, SA and NC licences carry conditions a
 * planner that rescales models cannot promise to keep.
 */
@Slf4j
@Service
public class PolyPizzaService {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};
    /** Poly Pizza's numeric id for "Furniture & Decor". */
    private static final int FURNITURE_CATEGORY = 4;
    /** Poly Pizza's fixed page size. */
    private static final int PAGE_SIZE = 32;
    private static final String PAGE_URL = "https://poly.pizza/m/";

    private final RoomieProperties.PolyPizza config;
    private final RestClient restClient;
    private final RoomieMetrics metrics;
    private final Cache<String, PolyPizzaSearchDto> searchCache = Caffeine.newBuilder()
            .maximumSize(2_000).expireAfterWrite(Duration.ofHours(6)).build();

    public PolyPizzaService(RoomieProperties properties, RestClient polyPizzaRestClient, RoomieMetrics metrics) {
        this.config = properties.polyPizza();
        this.restClient = polyPizzaRestClient;
        this.metrics = metrics;
    }

    public PolyPizzaSearchDto search(String query, int page) {
        if (!config.enabled()) {
            throw new PolyPizzaDisabledException();
        }
        String normalised = query.trim().toLowerCase(Locale.ROOT);
        String key = normalised + "|" + page;
        PolyPizzaSearchDto cached = searchCache.getIfPresent(key);
        if (cached != null) {
            metrics.polyPizza("search", "hit");
            return cached;
        }
        try {
            Map<String, Object> response = restClient.get()
                    .uri(config.apiUrl() + "/search/{q}?Category={category}&Limit={limit}&Page={page}",
                            normalised, FURNITURE_CATEGORY, PAGE_SIZE, page)
                    .header("x-auth-token", config.apiKey())
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(JSON_MAP);
            PolyPizzaSearchDto result = parseSearch(response, page);
            searchCache.put(key, result);
            metrics.polyPizza("search", "miss");
            return result;
        } catch (RestClientException ex) {
            metrics.polyPizza("search", "error");
            log.error("Poly Pizza search for '{}' failed", normalised, ex);
            throw new BadGatewayException("Poly Pizza search is unavailable");
        }
    }

    PolyPizzaSearchDto parseSearch(Map<String, Object> response, int page) {
        if (response == null) {
            return new PolyPizzaSearchDto(List.of(), 0, false);
        }
        int total = response.get("total") instanceof Number n ? n.intValue() : 0;
        List<PolyPizzaModelDto> results = new ArrayList<>();
        if (response.get("results") instanceof List<?> hits) {
            for (Object hit : hits) {
                if (hit instanceof Map<?, ?> model) {
                    toDto(model).ifPresent(results::add);
                }
            }
        }
        return new PolyPizzaSearchDto(results, total, (page + 1) * PAGE_SIZE < total);
    }

    private Optional<PolyPizzaModelDto> toDto(Map<?, ?> model) {
        String id = text(model.get("ID"));
        String title = text(model.get("Title"));
        String download = text(model.get("Download"));
        String licence = licence(text(model.get("Licence")));
        if (id == null || title == null || licence == null || Boolean.TRUE.equals(model.get("Animated"))) {
            return Optional.empty();
        }
        if (!onModelHost(download) || !download.toLowerCase(Locale.ROOT).endsWith(".glb")) {
            return Optional.empty();
        }
        String creator = model.get("Creator") instanceof Map<?, ?> c ? text(c.get("Username")) : null;
        String thumbnail = text(model.get("Thumbnail"));
        String attribution = text(model.get("Attribution"));
        List<String> tags = new ArrayList<>();
        if (model.get("Tags") instanceof List<?> list) {
            list.stream().map(PolyPizzaService::text).filter(t -> t != null).limit(12).forEach(tags::add);
        }
        String byline = creator == null ? "unknown" : creator;
        return Optional.of(new PolyPizzaModelDto(
                id,
                title,
                byline,
                licence,
                attribution != null ? attribution : "\"" + title + "\" by " + byline + ", " + PAGE_URL + id,
                PAGE_URL + id,
                download,
                onModelHost(thumbnail) ? thumbnail : null,
                model.get("Tri Count") instanceof Number n ? n.intValue() : 0,
                tags));
    }

    /** "CC0 1.0" and "CC-BY 3.0" in, "CC0" and "CC-BY" out; anything with more conditions is dropped. */
    static String licence(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim().toUpperCase(Locale.ROOT).split("\\s+")[0];
        return switch (name) {
            case "CC0" -> "CC0";
            case "CC-BY" -> "CC-BY";
            default -> null;
        };
    }

    private boolean onModelHost(String url) {
        if (url == null) {
            return false;
        }
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && config.modelHost().equalsIgnoreCase(uri.getHost());
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static String text(Object value) {
        return value instanceof String s && !s.isBlank() ? s.trim() : null;
    }
}
