package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.HttpMessageNotWritableException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void aClientThatLeftBeforeTheResponseWasWrittenIsNotAnError() {
        assertThat(handler.unwritable(
                        new HttpMessageNotWritableException("Could not write JSON", new IOException("Broken pipe"))))
                .isNull();
    }

    @Test
    void aResponseThatCannotBeSerializedStaysAnError() {
        HttpMessageNotWritableException broken =
                new HttpMessageNotWritableException("Could not write JSON", new IllegalStateException("cycle"));

        assertThatThrownBy(() -> handler.unwritable(broken)).isSameAs(broken);
    }
}
