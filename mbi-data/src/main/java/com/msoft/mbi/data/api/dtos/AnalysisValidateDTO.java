package com.msoft.mbi.data.api.dtos;

/** Current wizard state to validate before saving (no id needed). */
public record AnalysisValidateDTO(String fromClause, String whereClause, int fieldCount) {
}
