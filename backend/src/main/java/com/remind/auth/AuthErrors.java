package com.remind.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {AuthController.class, AuthMailController.class})
public class AuthErrors {
    private static final Logger log = LoggerFactory.getLogger(AuthErrors.class);

    @ExceptionHandler(AuthException.class)
    ResponseEntity<AuthDtos.ApiError> known(AuthException error) {
        var response = ResponseEntity.status(error.status());
        if (error.retryAfterSeconds() != null) response.header(HttpHeaders.RETRY_AFTER, String.valueOf(error.retryAfterSeconds()));
        return response.body(new AuthDtos.ApiError(error.code(), error.getMessage(), error.retryAfterSeconds()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<AuthDtos.ApiError> unreadable(Exception error) {
        return ResponseEntity.badRequest().body(new AuthDtos.ApiError("INVALID_INPUT", "입력 내용을 확인해 주세요.", null));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<AuthDtos.ApiError> unexpected(Exception error) {
        log.error("Auth request failed", error);
        return ResponseEntity.internalServerError()
            .body(new AuthDtos.ApiError("SERVER_ERROR", "처리하지 못했어요. 잠시 후 다시 시도해 주세요.", null));
    }
}
