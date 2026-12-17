package com.kakum.lodge.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.dto.CancellationRequest;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import org.junit.jupiter.api.Test;

/** The edge cases of the minLength correction that the real description does not exercise. */
class OpenApiConfigurationTest {

    @Test
    void ignoresASchemaThatIsNotFromTheDtoPackage() {
        assertTrue(OpenApiConfiguration.dtoRecord("ApiError").isEmpty());
    }

    @Test
    void ignoresADtoClassThatIsNotARecord() {
        assertTrue(OpenApiConfiguration.dtoRecord("CheckOutAfterCheckInValidator").isEmpty());
    }

    @Test
    void findsTheRecordASchemaWasGeneratedFrom() {
        assertEquals(CancellationRequest.class,
                OpenApiConfiguration.dtoRecord("CancellationRequest").orElseThrow());
    }

    @Test
    void leavesASchemaWithoutPropertiesAsItIs() {
        Schema<?> schema = new ObjectSchema();

        OpenApiConfiguration.markNotBlankFields(CancellationRequest.class, schema);

        assertNull(schema.getProperties());
    }

    @Test
    void keepsALargerDocumentedMinimum() {
        Schema<?> reason = new StringSchema().minLength(5);
        Schema<?> schema = new ObjectSchema().addProperty("reason", reason);

        OpenApiConfiguration.markNotBlankFields(CancellationRequest.class, schema);

        assertEquals(5, reason.getMinLength());
    }

    @Test
    void raisesAZeroMinimumToOne() {
        Schema<?> reason = new StringSchema().minLength(0);
        Schema<?> schema = new ObjectSchema().addProperty("reason", reason);

        OpenApiConfiguration.markNotBlankFields(CancellationRequest.class, schema);

        assertEquals(1, reason.getMinLength());
    }
}
