package com.msoft.mbi.data.api.data.inputs;

import lombok.Data;

/**
 * Partial update for analysis-level settings that do not affect the
 * generated table (no report re-execution needed).
 */
@Data
public class AnalysisPatch {

    private Boolean paginate;
}
