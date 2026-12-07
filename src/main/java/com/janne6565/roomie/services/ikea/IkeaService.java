package com.janne6565.roomie.services.ikea;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.model.core.IkeaModelDto;
import com.janne6565.roomie.model.core.IkeaProductDto;
import com.janne6565.roomie.model.exception.BadGatewayException;
import com.janne6565.roomie.model.exception.IkeaModelNotFoundException;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Proxy for IKEA's product search and 3D models, using the same public endpoints IKEA's own
 * website calls. Going through the server keeps the browser off IKEA's CORS rules, and the caches
 * mean a popular sofa is fetched from IKEA once rather than once per visitor.
 */
@Slf4j
@Service
public class IkeaService {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};
    private static final Pattern ITEM_NO = Pattern.compile("^[sS]?\\d{8}$");
    private static final int MAX_RESULTS = 48;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_BAD_REQUEST = 400;
    private static final long BYTES_PER_MEGABYTE = 1024L * 1024L;
    private static final double MM_PER_CM = 10.0;

    private final RoomieProperties.Ikea config;
    private final RestClient restClient;
    private final RoomieMetrics metrics;
    private final Cache<String, List<IkeaProductDto>> searchCache = Caffeine.newBuilder()
            .maximumSize(2_000).expireAfterWrite(Duration.ofHours(6)).build();
    private final Cache<String, Optional<ModelInfo>> modelInfoCache = Caffeine.newBuilder()
            .maximumSize(5_000).expireAfterWrite(Duration.ofDays(1)).build();
    private final Cache<String, byte[]> modelCache;

    public IkeaService(RoomieProperties properties, RestClient ikeaRestClient, RoomieMetrics metrics) {
        this.config = properties.ikea();
        this.restClient = ikeaRestClient;
        this.metrics = metrics;
        this.modelCache = Caffeine.newBuilder()
                .maximumWeight(config.modelCacheMegabytes() * BYTES_PER_MEGABYTE)
                .<String, byte[]>weigher((key, bytes) -> bytes.length)
                .expireAfterAccess(Duration.ofDays(1))
                .build();
    }

    public List<IkeaProductDto> search(String query, int limit) {
        String normalised = query.trim().toLowerCase(Locale.ROOT);
        int size = Math.clamp(limit, 1, MAX_RESULTS);
        String key = normalised + "|" + size;
        List<IkeaProductDto> cached = searchCache.getIfPresent(key);
        if (cached != null) {
            metrics.ikea("search", "hit");
            return cached;
        }
        Map<String, Object> body = Map.of(
                "searchParameters", Map.of("input", normalised, "type", "QUERY"),
                "components", List.of(Map.of(
                        "component", "PRIMARY_AREA",
                        "columns", 4,
                        "types", Map.of("main", "PRODUCT", "breakouts", List.of()),
                        "window", Map.of("offset", 0, "size", size))));
        try {
            Map<String, Object> response = restClient.post()
                    .uri(config.searchUrl() + "/" + config.country() + "/" + config.language() + "/search?c=sr&v=20210322")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .header("User-Agent", config.userAgent())
                    .body(body)
                    .retrieve()
                    .body(JSON_MAP);
            List<IkeaProductDto> results = parseSearch(response);
            searchCache.put(key, results);
            metrics.ikea("search", "miss");
            return results;
        } catch (RestClientException ex) {
            metrics.ikea("search", "error");
            log.error("IKEA search for '{}' failed", normalised, ex);
            throw new BadGatewayException("IKEA search is unavailable");
        }
    }

    /** Footprint and model location for an item, or 404 when IKEA has no 3D model for it. */
    public IkeaModelDto modelInfo(String itemNo) {
        String id = normaliseItemNo(itemNo);
        ModelInfo info = resolveModelInfo(id).orElseThrow(() -> new IkeaModelNotFoundException(id));
        return new IkeaModelDto(id, info.name(), info.widthCm(), info.depthCm(), info.heightCm(),
                "/api/v1/ikea/products/" + id + "/model.glb");
    }

    public byte[] modelFile(String itemNo) {
        String id = normaliseItemNo(itemNo);
        byte[] cached = modelCache.getIfPresent(id);
        if (cached != null) {
            metrics.ikea("model-file", "hit");
            return cached;
        }
        ModelInfo info = resolveModelInfo(id).orElseThrow(() -> new IkeaModelNotFoundException(id));
        try {
            byte[] bytes = restClient.get()
                    .uri(info.modelUrl())
                    .header("X-Client-Id", config.clientId())
                    .header("User-Agent", config.userAgent())
                    .retrieve()
                    .body(byte[].class);
            if (bytes == null || bytes.length == 0) {
                throw new IkeaModelNotFoundException(id);
            }
            modelCache.put(id, bytes);
            metrics.ikea("model-file", "miss");
            return bytes;
        } catch (RestClientException ex) {
            metrics.ikea("model-file", "error");
            log.error("Downloading the IKEA model for {} failed", id, ex);
            throw new BadGatewayException("IKEA model download failed");
        }
    }

    private Optional<ModelInfo> resolveModelInfo(String itemNo) {
        Optional<ModelInfo> cached = modelInfoCache.getIfPresent(itemNo);
        if (cached != null) {
            metrics.ikea("model-info", "hit");
            return cached;
        }
        // Combination products ("s" prefix) are only known to the model API without the prefix.
        String bare = itemNo.replaceFirst("^[sS]", "");
        Optional<ModelInfo> info = fetchModelInfo(bare);
        modelInfoCache.put(itemNo, info);
        metrics.ikea("model-info", "miss");
        return info;
    }

    private Optional<ModelInfo> fetchModelInfo(String itemNo) {
        try {
            Map<String, Object> data = restClient.get()
                    .uri(config.modelApiUrl() + "/" + config.country() + "/" + config.language() + "/rotera/data/model/" + itemNo + "/")
                    .header("X-Client-Id", config.clientId())
                    .header("User-Agent", config.userAgent())
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        throw new HttpClientErrorException(response.getStatusCode());
                    })
                    .body(JSON_MAP);
            if (data == null || !(data.get("modelUrl") instanceof String modelUrl) || modelUrl.isBlank()) {
                return Optional.empty();
            }
            if (!modelUrl.startsWith(config.modelApiUrl() + "/")) {
                // The server fetches whatever this names, so only IKEA's own model host counts.
                log.warn("IKEA answered {} with a model on an unexpected host", itemNo);
                return Optional.empty();
            }
            Map<String, Double> measures = measurements(data.get("measurements"));
            Double width = firstOf(measures, "width", "max. width", "length");
            Double depth = firstOf(measures, "depth", "max. depth", "min. depth", "diameter");
            Double height = firstOf(measures, "height", "max. height");
            String name = data.get("productName") instanceof String n ? n : itemNo;
            return Optional.of(new ModelInfo(modelUrl, name, width, depth, height));
        } catch (HttpClientErrorException ex) {
            int status = ex.getStatusCode().value();
            if (status == HTTP_NOT_FOUND || status == HTTP_BAD_REQUEST) {
                return Optional.empty();
            }
            // 403/429 mean IKEA refused us (its CDN blocks data-centre addresses), not that the
            // product has no model. Answer 502 and do not cache, so it is retried later.
            metrics.ikea("model-info", "refused");
            log.warn("IKEA refused the model lookup for {} with {}", itemNo, status);
            throw new BadGatewayException("IKEA refused the model lookup");
        } catch (RestClientException ex) {
            metrics.ikea("model-info", "error");
            log.error("IKEA model lookup for {} failed", itemNo, ex);
            throw new BadGatewayException("IKEA model lookup failed");
        }
    }

    /** IKEA reports millimetres keyed by a human label ("max. width"); we answer in centimetres. */
    private static Map<String, Double> measurements(Object raw) {
        Map<String, Double> result = new java.util.HashMap<>();
        if (raw instanceof List<?> list) {
            for (Object entry : list) {
                if (entry instanceof Map<?, ?> map && map.get("measurementType") instanceof String type
                        && map.get("value") instanceof Number value) {
                    result.putIfAbsent(type.toLowerCase(Locale.ROOT), value.doubleValue() / MM_PER_CM);
                }
            }
        }
        return result;
    }

    private static Double firstOf(Map<String, Double> measures, String... keys) {
        for (String key : keys) {
            if (measures.containsKey(key)) {
                return measures.get(key);
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked") // IKEA's JSON is untyped; every cast is guarded by instanceof.
    private static List<IkeaProductDto> parseSearch(Map<String, Object> response) {
        List<IkeaProductDto> results = new ArrayList<>();
        if (response == null || !(response.get("results") instanceof List<?> blocks) || blocks.isEmpty()
                || !(blocks.getFirst() instanceof Map<?, ?> block) || !(block.get("items") instanceof List<?> items)) {
            return results;
        }
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> wrapper)) {
                continue;
            }
            Map<String, Object> product = (Map<String, Object>) (wrapper.get("product") instanceof Map<?, ?> p ? p : wrapper);
            String itemNo = text(product.get("itemNo"));
            String name = text(product.get("name"));
            if (itemNo == null || name == null) {
                continue;
            }
            results.add(new IkeaProductDto(itemNo, name, orEmpty(text(product.get("typeName"))),
                    blankToNull(text(product.get("itemMeasureReferenceText"))), price(product.get("salesPrice")),
                    text(product.get("mainImageUrl")), text(product.get("pipUrl"))));
        }
        return results;
    }

    private static String price(Object salesPrice) {
        if (salesPrice instanceof Map<?, ?> price && price.get("numeral") instanceof Number numeral) {
            Object currency = price.get("currencyCode");
            return String.format(Locale.ROOT, "%.2f %s", numeral.doubleValue(), currency == null ? "" : currency).trim();
        }
        return null;
    }

    static String normaliseItemNo(String itemNo) {
        String digits = itemNo == null ? "" : itemNo.replace(".", "").trim();
        if (!ITEM_NO.matcher(digits).matches()) {
            throw new IkeaModelNotFoundException(itemNo == null ? "" : itemNo);
        }
        return digits.toLowerCase(Locale.ROOT);
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private record ModelInfo(String modelUrl, String name, Double widthCm, Double depthCm, Double heightCm) {}
}
