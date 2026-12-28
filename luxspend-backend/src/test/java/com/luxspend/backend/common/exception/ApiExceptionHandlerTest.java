package com.luxspend.backend.common.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import org.slf4j.MDC;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler exceptionHandler = new ApiExceptionHandler();

    @Test
    void validationErrorsReturnProblemDetailsWithFieldMessages() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "amount", "Amount must be positive."));
        Method method = ApiExceptionHandlerTest.class.getDeclaredMethod("validRequest", Object.class);
        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(
                new MethodParameter(method, 0),
                bindingResult
        );

        var response = exceptionHandler.handleValidation(exception);
        ProblemDetail problem = response.getBody();

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Request validation failed", problem.getTitle());
        assertEquals(List.of(Map.of("field", "amount", "message", "Amount must be positive.")),
                problem.getProperties().get("errors"));
    }

    @Test
    void integrityConflictsIncludeCorrelationIdWithoutExposingDatabaseDetails() {
        MDC.put("correlationId", "request-123");
        try {
            var response = exceptionHandler.handleConflict(
                    new DataIntegrityViolationException("private constraint name")
            );

            assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
            assertEquals("Conflict", response.getBody().getTitle());
            assertEquals("The requested change conflicts with existing data.", response.getBody().getDetail());
            assertEquals("request-123", response.getBody().getProperties().get("correlationId"));
        } finally {
            MDC.clear();
        }
    }

    @Test
    void statusAndUnexpectedErrorsReturnSafeProblemDetails() {
        MDC.put("correlationId", "request-456");
        try {
            var notFound = exceptionHandler.handleStatus(new ResponseStatusException(HttpStatus.NOT_FOUND));
            var unexpected = exceptionHandler.handleUnexpected(new IllegalStateException("internal detail"));

            assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());
            assertEquals(HttpStatus.NOT_FOUND.getReasonPhrase(), notFound.getBody().getDetail());
            assertEquals("request-456", notFound.getBody().getProperties().get("correlationId"));
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, unexpected.getStatusCode());
            assertEquals("An unexpected error occurred.", unexpected.getBody().getDetail());
            assertEquals("request-456", unexpected.getBody().getProperties().get("correlationId"));
        } finally {
            MDC.clear();
        }
    }

    @Test
    void validationErrorsWithoutDefaultMessageUseSafeFallback() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "name", null));
        Method method = ApiExceptionHandlerTest.class.getDeclaredMethod("validRequest", Object.class);
        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(
                new MethodParameter(method, 0),
                bindingResult
        );

        var response = exceptionHandler.handleValidation(exception);
        @SuppressWarnings("unchecked")
        List<Map<String, String>> errors = (List<Map<String, String>>) response.getBody()
                .getProperties().get("errors");

        assertEquals(List.of(Map.of("field", "name", "message", "Invalid value")), errors);
    }

    private void validRequest(Object request) {
    }
}
