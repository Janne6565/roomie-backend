package com.janne6565.roomie.configuration;

import io.swagger.v3.oas.models.SpecVersion;
import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Marks every property the server may answer with null as nullable in the published schema.
 *
 * <p>springdoc's only way to say "maybe absent" is leaving a field out of {@code required}, which
 * Orval turns into {@code field?: T}. Jackson sends an explicit {@code null}, so the generated type
 * would lie. Not-required therefore means nullable: the client generates {@code T | null}. Fields
 * with {@code @NotNull} and friends are already required and stay untouched.
 *
 * <p>Copied from the Rekordo backend, where the 3.1 serialisation traps are documented and tested.
 */
@Configuration
public class NullableSchemaCustomizer {

    @Bean
    public OpenApiCustomizer nullableOptionalProperties() {
        return openApi -> {
            if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
                return;
            }
            openApi.getComponents().getSchemas().values().forEach(NullableSchemaCustomizer::apply);
        };
    }

    private static void apply(Schema<?> schema) {
        Map<String, Schema> properties = schema.getProperties();
        if (properties == null) {
            return;
        }
        Set<String> required = schema.getRequired() == null ? Set.of() : Set.copyOf(schema.getRequired());
        for (Map.Entry<String, Schema> entry : properties.entrySet()) {
            Schema<?> property = entry.getValue();
            // Nested inline objects (a record inside a record that springdoc did not lift into
            // its own component) carry their own properties and their own required list.
            apply(property);
            if (required.contains(entry.getKey())) {
                continue;
            }
            if (property.get$ref() != null) {
                // A $ref carries no type of its own to widen, so the union has to be spelt out.
                // `anyOf` rather than `oneOf`: the two branches are not mutually exclusive to a
                // validator, and every generator reads anyOf as the plain union it is.
                entry.setValue(schema31()
                        .anyOf(List.of(schema31().$ref(property.get$ref()), nullBranch())));
            } else if (property.getTypes() != null && !property.getTypes().isEmpty()) {
                property.addType("null");
            } else if (property.getType() != null) {
                // A schema built through 3.0's single `type` field rather than 3.1's set. Its
                // own type has to be carried over first, or widening it would erase it.
                property.addType(property.getType());
                property.addType("null");
            }
        }
    }

    /** OpenAPI 3.1 spells null as a type, not as 3.0's `nullable` flag -- which it ignores. */
    private static Schema<?> nullBranch() {
        Schema<?> nullSchema = schema31();
        nullSchema.addType("null");
        return nullSchema;
    }

    /**
     * A schema that serialises under 3.1's rules like the ones springdoc built.
     *
     * Without the explicit version a hand-made schema defaults to 3.0, where the serialiser
     * reads the single `type` field and ignores `types` -- so the null branch came out as an
     * empty `{}`, which every generator reads as "anything".
     */
    private static Schema<?> schema31() {
        return new Schema<>().specVersion(SpecVersion.V31);
    }
}
