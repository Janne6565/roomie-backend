package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;

/**
 * What placing an IKEA product needs: its footprint and height in centimetres (from IKEA's own
 * measurements, null when IKEA does not publish one) and where to fetch the GLB from us.
 */
public record IkeaModelDto(
        @NotNull String itemNo,
        @NotNull String name,
        Double widthCm,
        Double depthCm,
        Double heightCm,
        @NotNull String modelPath) {}
