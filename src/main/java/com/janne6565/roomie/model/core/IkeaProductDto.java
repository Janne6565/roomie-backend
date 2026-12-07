package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;

/** A search hit. Price and dimensions are display strings, exactly as IKEA formats them. */
public record IkeaProductDto(
        @NotNull String itemNo,
        @NotNull String name,
        @NotNull String typeName,
        String measureText,
        String price,
        String imageUrl,
        String productUrl) {}
