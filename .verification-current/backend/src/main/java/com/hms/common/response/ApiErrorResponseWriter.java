package com.hms.common.response;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class ApiErrorResponseWriter {

    private static final String REQUEST_ID_ATTRIBUTE = "requestId";

    private final ObjectMapper objectMapper;

    public ApiErrorResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
                      String code, String message) throws IOException {
        write(request, response, status, code, message, List.of());
    }

    public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
                      String code, String message, List<String> details) throws IOException {
        Object requestId = request.getAttribute(REQUEST_ID_ATTRIBUTE);
        String value = requestId instanceof String id && !id.isBlank() ? id : null;
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        // The servlet container owns the response writer.
        java.io.PrintWriter writer = response.getWriter();
        objectMapper.writeValue(writer, ApiErrorResponse.failure(code, message, details, value));
    }
}
