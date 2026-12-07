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
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Proxy for IKEA's product search (the public endpoint IKEA's own website calls) and for the IKEA
 * 3D model API in the cluster. Going through the server keeps the browser off IKEA's CORS rules and
 * the model API's token, and the caches mean a popular sofa is fetched once rather than per visitor.
 */
@Slf4j
@Service
public class IkeaService {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};
    private static final Pattern ITEM_NO = Pattern.compile("^[sS]?\\d{8}$");
    private static final int MAX_RESULTS = 48;
    private static final int HTTP_NOT_FOUND = 404;
    private static final long BYTES_PER_MEGABYTE = 1024L * 1024L;
    private static final MediaType MODEL_GLB = MediaType.parseMediaType("model/gltf-binary");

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
        if (config.modelApiToken() == null || config.modelApiToken().isBlank()) {
            log.warn("No IKEA model API token (ROOMIE_IKEA_MODEL_API_TOKEN): IKEA products are placed without 3D models");
        }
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

    /** Footprint and model location for an item, or 404 when there is no 3D model for it. */
    public IkeaModelDto modelInfo(String itemNo) {
        String id = normaliseItemNo(itemNo);
        ModelInfo info = resolveModelInfo(id).orElseThrow(() -> new IkeaModelNotFoundException(id));
        return new IkeaModelDto(id, id, info.widthCm(), info.depthCm(), info.heightCm(),
                "/api/v1/ikea/products/" + id + "/model.glb");
    }

    public byte[] modelFile(String itemNo) {
        String id = normaliseItemNo(itemNo);
        byte[] cached = modelCache.getIfPresent(id);
        if (cached != null) {
            metrics.ikea("model-file", "hit");
            return cached;
        }
        resolveModelInfo(id).orElseThrow(() -> new IkeaModelNotFoundException(id));
        // Resolving downloads and caches the file; it is only fetched again if evicted since.
        byte[] bytes = modelCache.getIfPresent(id);
        if (bytes == null) {
            bytes = fetchModel(id).orElseThrow(() -> new IkeaModelNotFoundException(id));
            modelCache.put(id, bytes);
        }
        metrics.ikea("model-file", "miss");
        return bytes;
    }

    /**
     * Whether the model API has the item, and its size. Sizes come from the model itself: the API
     * serves only files, and the model is what gets drawn, so its box is the honest footprint.
     */
    private Optional<ModelInfo> resolveModelInfo(String itemNo) {
        Optional<ModelInfo> cached = modelInfoCache.getIfPresent(itemNo);
        if (cached != null) {
            metrics.ikea("model-info", "hit");
            return cached;
        }
        Optional<byte[]> model = fetchModel(itemNo);
        model.ifPresent(bytes -> modelCache.put(itemNo, bytes));
        Optional<ModelInfo> info = model.map(bytes -> GlbBounds.of(bytes)
                .map(size -> new ModelInfo(size.widthCm(), size.depthCm(), size.heightCm()))
                .orElseGet(() -> {
                    log.warn("The IKEA model for {} has no readable bounds; placing it at its listed size", itemNo);
                    return new ModelInfo(null, null, null);
                }));
        modelInfoCache.put(itemNo, info);
        metrics.ikea("model-info", "miss");
        return info;
    }

    /** The GLB for an item, or empty when the model API has none (or is not set up here). */
    private Optional<byte[]> fetchModel(String itemNo) {
        if (config.modelApiToken() == null || config.modelApiToken().isBlank()) {
            return Optional.empty();
        }
        // Combination products ("s" prefix) are stored under the bare number.
        String bare = itemNo.replaceFirst("^[sS]", "");
        try {
            byte[] bytes = restClient.get()
                    .uri(config.modelApiUrl() + "/v1/models/" + bare)
                    .header("Authorization", "Bearer " + config.modelApiToken().strip())
                    .header("User-Agent", config.userAgent())
                    .accept(MODEL_GLB, MediaType.APPLICATION_OCTET_STREAM)
                    .retrieve()
                    .body(byte[].class);
            return bytes == null || bytes.length == 0 ? Optional.empty() : Optional.of(bytes);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode().value() == HTTP_NOT_FOUND) {
                return Optional.empty();
            }
            // 401/403 mean our token is wrong, not that the product has no model: answer 502 and
            // do not cache, so it works again once the token is fixed.
            metrics.ikea("model-info", "refused");
            log.error("The IKEA model API refused {} with {}", bare, ex.getStatusCode().value());
            throw new BadGatewayException("IKEA model lookup failed");
        } catch (RestClientException ex) {
            metrics.ikea("model-info", "error");
            log.error("IKEA model download for {} failed", bare, ex);
            throw new BadGatewayException("IKEA model lookup failed");
        }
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

    private record ModelInfo(Double widthCm, Double depthCm, Double heightCm) {}
}
