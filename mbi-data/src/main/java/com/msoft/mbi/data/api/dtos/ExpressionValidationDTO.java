package com.msoft.mbi.data.api.dtos;

import java.util.List;

/**
 * Result of validating a calculated-field expression:
 * {@code valid} plus either the referenced field titles or the error.
 */
public record ExpressionValidationDTO(boolean valid, List<String> fields, String error) {
}
