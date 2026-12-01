package com.foodrescue.catalog.api;

import com.foodrescue.catalog.domain.exception.CatalogException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class CatalogError {
    private static final Logger log = LoggerFactory.getLogger(CatalogError.class);

    @ExceptionHandler(CatalogException.class)
    public ResponseEntity<ErrorBody> catalog(CatalogException ex, HttpServletRequest request) {
        return ResponseEntity.status(ex.status()).body(body(ex.code(), ex.getMessage(), List.of(), request));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorBody> validation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<FieldError> details = ex.getBindingResult().getFieldErrors().stream()
                .map(field -> new FieldError(field.getField(), field.getDefaultMessage())).toList();
        return ResponseEntity.badRequest().body(body("VALIDATION_ERROR", "Dữ liệu không hợp lệ", details, request));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorBody> badInput(Exception ex, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(body("VALIDATION_ERROR", "Yêu cầu không hợp lệ", List.of(), request));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> unexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse response) {
            int status = response.getStatusCode().value();
            return ResponseEntity.status(status)
                    .body(body("REQUEST_ERROR", "Yêu cầu không hợp lệ", List.of(), request));
        }
        log.error("Unhandled exception on {}", request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(body("INTERNAL_ERROR", "Lỗi hệ thống tạm thời, vui lòng thử lại sau", List.of(), request));
    }

    private ErrorBody body(String code, String message, List<FieldError> details, HttpServletRequest request) {
        return new ErrorBody(code, message, details, OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")),
                request.getRequestURI());
    }

    public record FieldError(String field, String message) {}
    public record ErrorBody(String code, String message, List<FieldError> details,
                            OffsetDateTime timestamp, String path) {}
}
