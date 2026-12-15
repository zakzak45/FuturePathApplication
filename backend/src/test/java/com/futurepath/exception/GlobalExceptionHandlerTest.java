package com.futurepath.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    @Test
    void returnsForbiddenWithAnActionableMessageForUnavailableAccounts() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        var response = handler.handleAccountAccessException(
                new AccountAccessException("This account is inactive. Contact a FuturePath administrator."));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("This account is inactive. Contact a FuturePath administrator.", response.getBody().message());
    }

    @Test
    void returnsNotFoundForRemovedRoutes() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        NoResourceFoundException exception = new NoResourceFoundException(HttpMethod.GET, "/api/bookings");

        var response = handler.handleNoResourceFoundException(exception);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND.value(), response.getBody().status());
    }
}
