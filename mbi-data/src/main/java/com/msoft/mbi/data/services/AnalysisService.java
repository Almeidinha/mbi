package com.msoft.mbi.data.services;

import tools.jackson.databind.node.ObjectNode;
import com.msoft.mbi.data.api.data.inputs.AnalysisInput;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import org.springframework.transaction.annotation.Transactional;


public interface AnalysisService {

    @Transactional(rollbackFor = Exception.class)
    IndicatorDTO createAnalysis(AnalysisInput analysisInput, String tenantId);

    @Transactional(rollbackFor = Exception.class)
    IndicatorDTO updateAnalysis(AnalysisInput analysisInput, int id);

    ObjectNode getTableAsJson(IndicatorDTO dto);

    /**
     * Executes the analysis once, caches the full table, and returns a page.
     * Passing null page/size returns the full table. When {@code refresh} is true
     * the cached table for this analysis is evicted first (forces a re-run).
     */
    ObjectNode getTableAsJson(IndicatorDTO dto, Integer page, Integer size, boolean refresh);

    /**
     * Updates analysis settings that do not change the generated table.
     * The cached report is kept, so nothing is re-executed.
     */
    IndicatorDTO patchAnalysis(int id, com.msoft.mbi.data.api.data.inputs.AnalysisPatch patch);

    /** Parses a calculated-field expression against the analysis fields. */
    com.msoft.mbi.data.api.dtos.ExpressionValidationDTO validateExpression(int id, String expression);

    /** Validates the current wizard state without executing it (fast pre-save check). */
    void validateAnalysis(com.msoft.mbi.data.api.dtos.AnalysisValidateDTO dto);

}
