package com.msoft.mbi.data.services;

import java.util.List;

public interface FieldValuesService {

    /**
     * Distinct non-null values of an analysis field, optionally filtered by a
     * search term, capped at {@code limit} rows.
     */
    List<String> findDistinctValues(int analysisId, int fieldId, String search, Integer limit);
}
