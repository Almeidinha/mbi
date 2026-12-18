package com.msoft.mbi.web.controllers.exceptions;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;

@RestControllerAdvice
public class RestResponseEntityExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RestResponseEntityExceptionHandler.class);

    @ExceptionHandler({ AccessDeniedException.class })
    public ResponseEntity<Object> handleAccessDeniedException(Exception ex, WebRequest request) {
        return new ResponseEntity<Object>("Access denied", new HttpHeaders(), HttpStatus.FORBIDDEN);
    }
    @ExceptionHandler(com.msoft.mbi.data.api.data.exception.BIException.class)
    public ResponseEntity<Object> handleInvalidFilter(com.msoft.mbi.data.api.data.exception.BIException exception) {
        return ResponseEntity.badRequest().body(java.util.Map.of("error", "Invalid request"));
    }

    @ExceptionHandler(jakarta.persistence.EntityNotFoundException.class)
    public ResponseEntity<Object> handleNotFound(jakarta.persistence.EntityNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(java.util.Map.of(
                "error", exception.getMessage() == null ? "Not found" : exception.getMessage()));
    }

    @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
    public ResponseEntity<Object> handleStaleUpdate(org.springframework.dao.OptimisticLockingFailureException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(java.util.Map.of("error", "Resource changed; reload and retry", "code", "STALE_VERSION"));
    }

    @ExceptionHandler(com.msoft.mbi.data.services.ConnectionInUseException.class)
    public ResponseEntity<Object> handleConnectionInUse(com.msoft.mbi.data.services.ConnectionInUseException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(java.util.Map.of("error", "Connection is in use", "code", "CONNECTION_IN_USE"));
    }

    @ExceptionHandler(com.msoft.mbi.data.services.AnalysisInUseException.class)
    public ResponseEntity<Object> handleAnalysisInUse(com.msoft.mbi.data.services.AnalysisInUseException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(java.util.Map.of("error", "Analysis is in use", "code", "ANALYSIS_IN_USE"));
    }

    @ExceptionHandler(com.msoft.mbi.data.services.AnalysisValidationException.class)
    public ResponseEntity<Object> handleAnalysisValidation(com.msoft.mbi.data.services.AnalysisValidationException exception) {
        log.warn("Analysis validation: {}", exception.getMessage());
        return ResponseEntity.badRequest().body(java.util.Map.of(
                "error", exception.getMessage(),
                "code", "ANALYSIS_INVALID"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleInvalidInput(IllegalArgumentException exception) {
        log.warn("Invalid request: {}", exception.getMessage());
        return ResponseEntity.badRequest().body(java.util.Map.of("error", "Invalid request"));
    }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    public ResponseEntity<Object> handleDatabaseError(org.springframework.dao.DataAccessException exception) {
        return ResponseEntity.internalServerError().body(java.util.Map.of("error", "Database operation failed"));
    }
    @ExceptionHandler(com.msoft.mbi.cube.limits.ReportLimitException.class)
    public ResponseEntity<Object> handleReportLimit(com.msoft.mbi.cube.limits.ReportLimitException exception) {
        int status = exception.getCode().equals("REPORT_CONCURRENCY_LIMIT") ? 429
                : (exception.getCode().equals("REPORT_TIMEOUT") || exception.getCode().equals("REPORT_CANCELLED")) ? 408 : 413;
        return ResponseEntity.status(status).body(java.util.Map.of("error", "Report resource limit exceeded", "code", exception.getCode()));
    }
}