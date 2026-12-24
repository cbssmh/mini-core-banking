package com.minibank.mini_core_banking.global;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.FieldError;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import com.minibank.mini_core_banking.domain.account.exception.ErrorCode;
import com.minibank.mini_core_banking.domain.account.exception.CustomException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CustomException.class)
    public ResponseEntity<?> handleCustomException(CustomException e) {
        log.info("request rejected code={} status={}",
                e.getErrorCode().name(), e.getErrorCode().getHttpStatus().value());
        return ResponseEntity
                .status(e.getErrorCode().getHttpStatus())
                .body(errorResponse(e.getErrorCode(), e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        log.info("invalid request fields={}",
                e.getBindingResult().getFieldErrors().stream().map(FieldError::getField).toList());
        return ResponseEntity
                .badRequest()
                .body(errorResponse(ErrorCode.INVALID_REQUEST, "Invalid request"));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> handleUnreadableRequest(HttpMessageNotReadableException e) {
        log.info("unreadable request body");
        return ResponseEntity.badRequest()
                .body(errorResponse(ErrorCode.INVALID_REQUEST, "Invalid request"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<?> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.info("invalid request parameter={}", e.getName());
        return ResponseEntity.badRequest()
                .body(errorResponse(ErrorCode.INVALID_REQUEST, "Invalid request"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleException(Exception e, HttpServletRequest request) {
        // Spring's own client errors (unknown path, wrong method, wrong media type) keep their status.
        if (e instanceof org.springframework.web.ErrorResponse spring
                && spring.getStatusCode().is4xxClientError()) {
            ErrorCode code = switch (spring.getStatusCode().value()) {
                case 404 -> ErrorCode.NOT_FOUND;
                case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
                default -> ErrorCode.INVALID_REQUEST;
            };
            log.info("request rejected method={} path={} status={}",
                    request.getMethod(), request.getRequestURI(), spring.getStatusCode().value());
            return ResponseEntity.status(spring.getStatusCode())
                    .headers(spring.getHeaders())
                    .body(errorResponse(code, code.getDefaultMessage()));
        }

        log.error("unexpected error method={} path={}", request.getMethod(), request.getRequestURI(), e);
        return ResponseEntity
                .internalServerError()
                .body(errorResponse(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.getDefaultMessage()));
    }

    private ErrorResponse errorResponse(ErrorCode errorCode, String message) {
        return new ErrorResponse(
                RequestIdHolder.getOrCreate(),
                errorCode.name(),
                message,
                LocalDateTime.now()
        );
    }
}
