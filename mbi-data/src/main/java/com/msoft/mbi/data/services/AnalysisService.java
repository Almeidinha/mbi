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

    /** Validates the current wizard state without executing it (fast pre-save check). */
    void validateAnalysis(com.msoft.mbi.data.api.dtos.AnalysisValidateDTO dto);

    /** Executes the analysis and returns the legacy HTML table. */
    String getTableAsHtml(IndicatorDTO dto);

}
