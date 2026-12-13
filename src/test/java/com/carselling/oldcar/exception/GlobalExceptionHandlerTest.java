package com.carselling.oldcar.exception;

import com.carselling.oldcar.dto.common.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");

    @Test
    void handleResourceNotFound_returns404() {
        ResponseEntity<ApiResponse<Object>> res = handler.handleResourceNotFoundException(
                new ResourceNotFoundException("Car", "id", "42"), request);
        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(Boolean.FALSE, res.getBody().getSuccess());
        assertEquals("RESOURCE_NOT_FOUND", res.getBody().getErrorCode());
    }

    @Test
    void handleResourceAlreadyExists_returns409() {
        ResponseEntity<ApiResponse<Object>> res = handler.handleResourceAlreadyExistsException(
                new ResourceAlreadyExistsException("Email already exists"), request);
        assertEquals(HttpStatus.CONFLICT, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(Boolean.FALSE, res.getBody().getSuccess());
        assertEquals("RESOURCE_ALREADY_EXISTS", res.getBody().getErrorCode());
    }

    @Test
    void handleAuthenticationFailed_returns401() {
        ResponseEntity<ApiResponse<Object>> res = handler.handleAuthenticationFailedException(
                new AuthenticationFailedException("Bad credentials"), request);
        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(Boolean.FALSE, res.getBody().getSuccess());
    }
}
