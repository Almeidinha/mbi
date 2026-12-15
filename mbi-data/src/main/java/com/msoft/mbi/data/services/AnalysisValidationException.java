package com.msoft.mbi.data.services;

/** User-fixable analysis configuration error (e.g. Cartesian product). */
public class AnalysisValidationException extends RuntimeException {
    public AnalysisValidationException(String message) {
        super(message);
    }
}
