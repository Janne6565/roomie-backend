package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** One page of furniture hits. {@code hasMore} says whether asking for the next page is worth it. */
public record PolyPizzaSearchDto(@NotNull List<PolyPizzaModelDto> results, int total, boolean hasMore) {}
