package com.kakum.lodge.config;

import com.kakum.lodge.dto.CabinBookingRequest;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.lang.reflect.RecordComponent;
import java.util.Map;
import java.util.Optional;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.ClassUtils;

/** Corrects the generated OpenAPI description where springdoc misdescribes a constraint. */
@Configuration
public class OpenApiConfiguration {

    /** The package of the request and response records the description is built from. */
    private static final String DTO_PACKAGE = CabinBookingRequest.class.getPackageName();

    /**
     * Documents every {@code @NotBlank} text field of a request record as at least one character
     * long. springdoc applies {@code @Size} after {@code @NotBlank}, so a field such as
     * {@code @NotBlank @Size(max = 100)} would otherwise be published with {@code minLength: 0}
     * although an empty value is rejected with 400. This runs on the finished description, after
     * springdoc, and changes only the documentation: validation is untouched.
     */
    @Bean
    OpenApiCustomizer notBlankFieldsAreNonEmpty() {
        return openApi -> openApi.getComponents().getSchemas()
                .forEach((name, schema) -> dtoRecord(name)
                        .ifPresent(record -> markNotBlankFields(record, schema)));
    }

    /**
     * Returns the DTO record a schema was generated from, if it was generated from one. Other
     * schemas, such as {@code GlobalExceptionHandler.ApiError}, have nothing to correct.
     */
    static Optional<Class<?>> dtoRecord(String schemaName) {
        String className = DTO_PACKAGE + "." + schemaName;
        ClassLoader loader = OpenApiConfiguration.class.getClassLoader();
        if (!ClassUtils.isPresent(className, loader)) {
            return Optional.empty();
        }
        Class<?> type = ClassUtils.resolveClassName(className, loader);
        return type.isRecord() ? Optional.of(type) : Optional.empty();
    }

    /** Sets minLength 1 on each property whose record component is {@code @NotBlank}. */
    static void markNotBlankFields(Class<?> record, Schema<?> schema) {
        Map<String, Schema> properties = Optional.ofNullable(schema.getProperties())
                .orElse(Map.of());
        for (RecordComponent component : record.getRecordComponents()) {
            Schema<?> property = properties.get(component.getName());
            // @NotBlank cannot target a record component, so it is read from the accessor.
            if (property != null && component.getAccessor().isAnnotationPresent(NotBlank.class)) {
                property.setMinLength(Math.max(1, Optional.ofNullable(property.getMinLength())
                        .orElse(0)));
            }
        }
    }
}
