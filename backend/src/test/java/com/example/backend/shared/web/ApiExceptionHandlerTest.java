package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.web.multipart.MultipartException;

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

    @Test
    void aRequestThatCannotBeParsedIsTheClientsMistake() {
        assertThat(handler.unreadableMultipart(new MultipartException("no boundary"))
                        .getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(handler.unreadableParameters(new InvalidParameterException("invalid chunk"))
                        .getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST.value());
    }
}
