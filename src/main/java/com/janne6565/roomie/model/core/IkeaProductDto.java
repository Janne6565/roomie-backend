package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;

/**
 * A search hit. Price and dimensions are display strings, exactly as IKEA formats them.
 * {@code hasModel} says whether the 3D model API has the item; null while that is unknown.
 */
public record IkeaProductDto(
        @NotNull String itemNo,
        @NotNull String name,
        @NotNull String typeName,
        String measureText,
        String price,
        String imageUrl,
        String productUrl,
        Boolean hasModel) {

    public IkeaProductDto withHasModel(Boolean value) {
        return new IkeaProductDto(itemNo, name, typeName, measureText, price, imageUrl, productUrl, value);
    }
}
