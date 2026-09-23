package com.recruitai.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private final ApiProblems problems;

    public GlobalExceptionHandler(ApiProblems problems) {
        this.problems = problems;
    }

    public record FieldError(String field, String code, String message) {}

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problems.create(servlet(request), HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR", "Correct the indicated fields.");
        List<FieldError> errors = Stream.concat(
                exception.getBindingResult().getFieldErrors().stream()
                        .map(error -> new FieldError(error.getField(), validationCode(error.getCode()), "Invalid field value.")),
                exception.getBindingResult().getGlobalErrors().stream()
                        .map(error -> new FieldError("$", validationCode(error.getCode()), "Invalid field combination.")))
                .toList();
        problem.setProperty("fieldErrors", errors);
        return new ResponseEntity<>(problem, headers, status);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (exception.isForReturnValue()) {
            return handleExceptionInternal(exception, null, headers, status, request);
        }
        ProblemDetail problem = problems.create(servlet(request), HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR", "Correct the indicated fields.");
        problem.setProperty("fieldErrors", exception.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream().map(error -> {
                    String field = result.getMethodParameter().getParameterName();
                    String[] codes = error.getCodes();
                    String code = codes == null || codes.length == 0 ? null : codes[codes.length - 1];
                    return new FieldError(field == null ? "$" : field, validationCode(code), "Invalid field value.");
                })).toList());
        return new ResponseEntity<>(problem, headers, status);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String code = switch (status.value()) {
            case 400 -> "MALFORMED_REQUEST";
            case 404 -> "NOT_FOUND";
            case 405 -> "METHOD_NOT_ALLOWED";
            case 413 -> "FILE_TOO_LARGE";
            case 415 -> "UNSUPPORTED_MEDIA_TYPE";
            default -> status.is5xxServerError() ? "INTERNAL_ERROR" : "VALIDATION_ERROR";
        };
        return new ResponseEntity<>(problems.create(servlet(request), HttpStatus.valueOf(status.value()),
                code, "The request could not be completed."), headers, status);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> constraints(ConstraintViolationException exception, HttpServletRequest request) {
        ProblemDetail problem = problems.create(request, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid request values.");
        problem.setProperty("fieldErrors", exception.getConstraintViolations().stream()
                .map(violation -> new FieldError(violation.getPropertyPath().toString(),
                        validationCode(violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName()),
                        "Invalid field value.")).toList());
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> forbidden(AccessDeniedException exception, HttpServletRequest request) {
        return respond(request, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access is denied.");
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> api(ApiException exception, HttpServletRequest request) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(exception.status());
        if (exception.retryAfterSeconds() != null) {
            response.header(HttpHeaders.RETRY_AFTER, exception.retryAfterSeconds().toString());
        }
        return response.body(problems.create(request, exception.status(), exception.code(), exception.getMessage()));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> version(OptimisticLockingFailureException exception, HttpServletRequest request) {
        return respond(request, HttpStatus.CONFLICT, "VERSION_CONFLICT", "The resource changed. Refresh before retrying.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> conflict(DataIntegrityViolationException exception, HttpServletRequest request) {
        return respond(request, HttpStatus.CONFLICT, "STATE_CONFLICT", "The operation conflicts with current data.");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ProblemDetail> unavailable(DataAccessException exception, HttpServletRequest request) {
        return respond(request, HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "The service is temporarily unavailable.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> unexpected(Exception exception, HttpServletRequest request) {
        // Exception messages/stack traces can contain SQL, tokens, or document content.
        LOG.error("Unhandled request failure: {}", exception.getClass().getSimpleName());
        return respond(request, HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred.");
    }

    private ResponseEntity<ProblemDetail> respond(HttpServletRequest request, HttpStatus status, String code, String detail) {
        return ResponseEntity.status(status).body(problems.create(request, status, code, detail));
    }

    private static HttpServletRequest servlet(WebRequest request) {
        return ((ServletWebRequest) request).getRequest();
    }

    private static String validationCode(String constraint) {
        if (constraint == null) return "INVALID_FORMAT";
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> "REQUIRED";
            case "Min", "Max", "DecimalMin", "DecimalMax", "Positive", "PositiveOrZero" -> "OUT_OF_RANGE";
            case "Size" -> "INVALID_FORMAT";
            default -> "INVALID_FORMAT";
        };
    }
}
