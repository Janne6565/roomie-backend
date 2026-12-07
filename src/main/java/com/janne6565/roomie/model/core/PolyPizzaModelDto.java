package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * One free model. {@code licence} is "CC0" or "CC-BY"; CC-BY models must show
 * {@code attribution}, which Poly Pizza words ready to display, with a link to {@code pageUrl}.
 */
public record PolyPizzaModelDto(
        @NotNull String id,
        @NotNull String title,
        @NotNull String creator,
        @NotNull String licence,
        @NotNull String attribution,
        @NotNull String pageUrl,
        @NotNull String modelUrl,
        String thumbnailUrl,
        int triCount,
        @NotNull List<String> tags) {}
