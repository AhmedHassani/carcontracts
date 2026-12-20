package com.ahd.backend.carcontracts.exception;

import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

@ControllerAdvice
@lombok.extern.slf4j.Slf4j
public class GlobalExceptionHandler {

    /* ─────────── AUTH / RSE ─────────── */

    @ExceptionHandler({ ResponseStatusException.class, AuthenticationException.class })
    public ResponseEntity<ApiErrorResponse> handleUnauthorized(Exception ex) {
        HttpStatus status;
        String message;
        if (ex instanceof ResponseStatusException rse) {
            status  = (HttpStatus) rse.getStatusCode();
            message = rse.getReason();
        } else {
            status  = HttpStatus.UNAUTHORIZED;
            message = ex.getMessage();
        }
        return buildResponse(status, ErrorMessages.toArabic(message, "تعذر إتمام العملية"), null);
    }

    /* ─────────── 404 / 400 ─────────── */

    // @PreAuthorize failures used to fall through to the generic 500 handler
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(Exception ex) {
        return buildResponse(HttpStatus.FORBIDDEN, "ليس لديك صلاحية للقيام بهذه العملية", null);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND,
                ErrorMessages.toArabic(ex.getMessage(), "العنصر المطلوب غير موجود"), null);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleBadRequest(BadRequestException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST,
                ErrorMessages.toArabic(ex.getMessage(), "البيانات المرسلة غير صحيحة"), null);
    }

    /* ─────────── BEAN-VALIDATION ─────────── */

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        // the field rule itself already says what is wrong, in Arabic where we have a translation
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> ErrorMessages.toArabic(fe.getDefaultMessage(),
                        "الحقل (" + fe.getField() + ") غير صحيح"))
                .orElse("البيانات المدخلة غير صحيحة");
        return buildResponse(HttpStatus.BAD_REQUEST, msg, null);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraint(ConstraintViolationException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST,
                ErrorMessages.toArabic(ex.getMessage(), "البيانات المدخلة غير صحيحة"), null);
    }

    /* ─────────── UNIQUE-CONSTRAINT / 409 ─────────── */

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateResourceException ex) {
        return buildResponse(HttpStatus.CONFLICT,
                ErrorMessages.toArabic(ex.getMessage(), "القيمة مستخدمة مسبقاً"),
                Map.of(ex.getField(), ex.getValue()));
    }

    /** Fallback when service forgot to pre-check and DB threw the error */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Database constraint violated", ex);
        return buildResponse(HttpStatus.CONFLICT, "القيمة مستخدمة مسبقاً", null);
    }

    /* ─────────── CATCH-ALL ─────────── */

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex) {
        // the English detail stays in the log; the user sees Arabic
        log.error("Unhandled exception", ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                ErrorMessages.toArabic(ex.getMessage(), "حدث خطأ غير متوقع، يرجى المحاولة مرة أخرى"),
                null);
    }

    /* ─────────── builder ─────────── */

    private ResponseEntity<ApiErrorResponse> buildResponse(HttpStatus status,
                                                           String message,
                                                           Map<String, Object> details) {
        ApiErrorResponse error = ApiErrorResponse.builder()
                .code(status.value())
                .message(message)
                .date(Instant.now())
                .build();
        return new ResponseEntity<>(error, status);
    }
}
