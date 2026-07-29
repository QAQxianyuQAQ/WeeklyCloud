package com.QAQxianyuQAQ.www.exception;

import com.QAQxianyuQAQ.www.filter.RequestIdFilter;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorEnvelope> handleApi(ApiException exception) {
        return ResponseEntity.status(exception.status()).body(error(
                exception.code(), exception.getMessage(), exception.details()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorEnvelope> handleValidation(MethodArgumentNotValidException exception) {
        List<ApiException.ErrorDetail> details = exception.getBindingResult().getFieldErrors().stream()
                .map(this::toDetail)
                .toList();
        return ResponseEntity.badRequest().body(error("VALIDATION_ERROR", "请求参数不正确", details));
    }

    @ExceptionHandler({ConstraintViolationException.class, MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class})
    ResponseEntity<ErrorEnvelope> handleMalformed(Exception exception) {
        return ResponseEntity.badRequest().body(error(
                "VALIDATION_ERROR", "请求参数不正确", List.of()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorEnvelope> handleConflict(DataIntegrityViolationException exception) {
        log.info("Database constraint rejected request: {}", exception.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error(
                "RESOURCE_CONFLICT", "数据与现有记录冲突", List.of()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorEnvelope> handleUnexpected(Exception exception) {
        log.error("Unhandled request failure", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error(
                "INTERNAL_ERROR", "服务暂时不可用", List.of()));
    }

    private ApiException.ErrorDetail toDetail(FieldError error) {
        return new ApiException.ErrorDetail(error.getField(), error.getDefaultMessage());
    }

    private ErrorEnvelope error(String code, String message, List<ApiException.ErrorDetail> details) {
        return new ErrorEnvelope(code, message, null, details.isEmpty() ? null : details,
                RequestIdFilter.currentRequestId());
    }

    public record ErrorEnvelope(
            String code,
            String message,
            Map<String, Object> data,
            List<ApiException.ErrorDetail> details,
            String requestId
    ) {}
}
