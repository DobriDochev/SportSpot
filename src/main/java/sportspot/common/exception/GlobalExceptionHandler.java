package sportspot.common.exception;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.Errors;
import org.springframework.validation.method.MethodValidationException;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import sportspot.common.dto.ApiErrorResponse;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final Set<String> CONFLICT_SQL_STATES = Set.of("23503", "23505", "23P01");

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Object> handleNotFound(ResourceNotFoundException ex, WebRequest request) {
        return handleExceptionInternal(ex,
                ApiErrorResponse.forDomainCode(HttpStatus.NOT_FOUND, ex.getCode()),
                HttpHeaders.EMPTY, HttpStatus.NOT_FOUND, request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<Object> handleBusinessRule(BusinessRuleException ex, WebRequest request) {
        var status = ex.getStatus();
        var body = status.is5xxServerError() ? ApiErrorResponse.forStatus(status)
                : ApiErrorResponse.forDomainCode(status, ex.getCode());
        return handleExceptionInternal(ex, body, HttpHeaders.EMPTY, status, request);
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<Object> handleConcurrentChange(ConcurrencyFailureException ex, WebRequest request) {
        var status = HttpStatus.CONFLICT;
        var body = new ApiErrorResponse(status, "CONCURRENT_MODIFICATION",
                "Операцията съвпадна с друга промяна. Обновете данните и опитайте отново.");
        return handleExceptionInternal(ex, body, HttpHeaders.EMPTY, status, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleDataIntegrityViolation(DataIntegrityViolationException ex, WebRequest request) {
        boolean conflict = ex.getMostSpecificCause() instanceof SQLException sql
                && sql.getSQLState() != null && CONFLICT_SQL_STATES.contains(sql.getSQLState());
        var status = conflict ? HttpStatus.CONFLICT : HttpStatus.INTERNAL_SERVER_ERROR;
        return handleExceptionInternal(ex, null, HttpHeaders.EMPTY, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleBindingErrors(ex, ex.getBindingResult(), headers, request);
    }

    @Override
    @SuppressWarnings("removal")
    protected ResponseEntity<Object> handleBindException(BindException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return handleBindingErrors(ex, ex.getBindingResult(), headers, request);
    }

    private ResponseEntity<Object> handleBindingErrors(Exception ex, Errors errors, HttpHeaders headers,
            WebRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        addBindingErrors(errors, details);
        if (errors.getFieldErrors().stream().anyMatch(error -> error.isBindingFailure())) {
            return invalidParameter(ex, details, headers, HttpStatus.BAD_REQUEST, request);
        }
        return validationError(ex, details, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleMethodValidation(ex, ex, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodValidationException(MethodValidationException ex,
            HttpHeaders headers, HttpStatus status, WebRequest request) {
        return handleMethodValidation(ex, ex, headers, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        for (var violation : ex.getConstraintViolations()) {
            boolean input = false;
            String field = "_global";
            for (var node : violation.getPropertyPath()) {
                if (node.getKind() == ElementKind.PARAMETER || node.getKind() == ElementKind.CROSS_PARAMETER) {
                    input = true;
                }
                if (node.getKind() == ElementKind.PARAMETER || node.getKind() == ElementKind.PROPERTY) {
                    field = node.getName();
                }
            }
            if (!input) {
                return handleExceptionInternal(ex, null, HttpHeaders.EMPTY, HttpStatus.INTERNAL_SERVER_ERROR, request);
            }
            details.putIfAbsent(field, "Невалидна стойност.");
        }
        if (details.isEmpty()) {
            return handleExceptionInternal(ex, null, HttpHeaders.EMPTY, HttpStatus.INTERNAL_SERVER_ERROR, request);
        }
        return validationError(ex, details, HttpHeaders.EMPTY, request);
    }

    private ResponseEntity<Object> handleMethodValidation(Exception ex, MethodValidationResult result,
            HttpHeaders headers, WebRequest request) {
        if (result.isForReturnValue()) {
            return handleExceptionInternal(ex, null, headers, HttpStatus.INTERNAL_SERVER_ERROR, request);
        }
        Map<String, String> details = new LinkedHashMap<>();
        for (var parameter : result.getAllValidationResults()) {
            if (parameter instanceof ParameterErrors errors) {
                addBindingErrors(errors, details);
            } else {
                String name = parameter.getMethodParameter().getParameterName();
                details.putIfAbsent(name == null ? "_global" : name, "Невалидна стойност.");
            }
        }
        return validationError(ex, details, headers, request);
    }

    private static void addBindingErrors(Errors errors, Map<String, String> details) {
        for (var error : errors.getFieldErrors()) {
            String message = error.isBindingFailure() ? "Невалиден формат." : validationMessage(error.getCode());
            details.putIfAbsent(error.getField(), message);
        }
        if (errors.hasGlobalErrors()) {
            details.putIfAbsent("_global", "Невалидна комбинация от полета.");
        }
    }

    private static String validationMessage(String code) {
        if (code == null) {
            return "Невалидна стойност.";
        }
        return switch (code) {
            case "NotBlank", "NotNull", "NotEmpty" -> "Полето е задължително.";
            case "Size" -> "Дължината е извън допустимите граници.";
            case "Email" -> "Невалиден имейл адрес.";
            case "Min", "Max", "DecimalMin", "DecimalMax" -> "Стойността е извън допустимите граници.";
            case "TextCharacters" -> "Текстът съдържа недопустими контролни знаци.";
            default -> "Невалидна стойност.";
        };
    }

    private ResponseEntity<Object> validationError(Exception ex, Map<String, String> details,
            HttpHeaders headers, WebRequest request) {
        var status = HttpStatus.BAD_REQUEST;
        if (details.isEmpty()) {
            details.put("_global", "Невалидни входни данни.");
        }
        var body = new ApiErrorResponse(status.value(), "VALIDATION_ERROR", "Невалидни входни данни.", details);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Object details = ex instanceof MethodArgumentTypeMismatchException parameter
                ? Map.of("parameter", parameter.getName()) : null;
        return invalidParameter(ex, details, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var details = Map.of("parameter", ex.getParameterName());
        if (ex.isMissingAfterConversion()) {
            return invalidParameter(ex, details, headers, status, request);
        }
        var body = new ApiErrorResponse(status.value(), "MISSING_PARAMETER", "Липсва задължителен параметър.", details);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    private ResponseEntity<Object> invalidParameter(Exception ex, Object details, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        var body = new ApiErrorResponse(status.value(), "INVALID_PARAMETER", "Невалиден параметър в заявката.", details);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var body = new ApiErrorResponse(status, "INVALID_REQUEST_BODY", "Тялото на заявката е невалидно.");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) throws Exception {
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex;
        }
        return handleExceptionInternal(ex, null, HttpHeaders.EMPTY, HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("API request failed with status {}", status.value(), ex);
        }
        Object responseBody = body instanceof ApiErrorResponse ? body : ApiErrorResponse.forStatus(status);
        var responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        return super.handleExceptionInternal(ex, responseBody, responseHeaders, status, request);
    }
}
