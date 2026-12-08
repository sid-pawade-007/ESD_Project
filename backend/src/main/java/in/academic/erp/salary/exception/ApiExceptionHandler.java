package in.academic.erp.salary.exception;

import in.academic.erp.salary.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(InvalidSalaryPeriodException.class)
    ResponseEntity<ApiError> invalidPeriod(InvalidSalaryPeriodException error, HttpServletRequest request) {
        return errorResponse(HttpStatus.BAD_REQUEST, error.getMessage(), request);
    }

    @ExceptionHandler({EmployeeNotFoundException.class, SalarySlipNotFoundException.class})
    ResponseEntity<ApiError> resourceMissing(RuntimeException error, HttpServletRequest request) {
        return errorResponse(HttpStatus.NOT_FOUND, error.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpectedFailure(Exception error, HttpServletRequest request) {
        LOG.error("Unexpected API failure ({})", error.getClass().getSimpleName());
        return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed.", request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception error, Object body,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        var status = HttpStatus.valueOf(statusCode.value());
        var message = switch (error) {
            case MissingServletRequestParameterException missing ->
                    "Required parameter '%s' is missing.".formatted(missing.getParameterName());
            case MethodArgumentTypeMismatchException invalid ->
                    "Invalid value for parameter '%s'.".formatted(invalid.getName());
            default -> status == HttpStatus.BAD_REQUEST ? "One or more request parameters are invalid."
                    : status.getReasonPhrase() + ".";
        };
        var path = ((ServletWebRequest) request).getRequest().getRequestURI();
        var responseHeaders = HttpHeaders.copyOf(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        return super.handleExceptionInternal(error, ApiError.of(status, message, path), responseHeaders, status, request);
    }

    private static ResponseEntity<ApiError> errorResponse(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiError.of(status, message, request.getRequestURI()));
    }
}
