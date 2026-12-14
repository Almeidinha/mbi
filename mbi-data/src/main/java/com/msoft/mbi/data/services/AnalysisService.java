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
     * Passing null page/size returns the full table (uncached shape).
     */
    ObjectNode getTableAsJson(IndicatorDTO dto, Integer page, Integer size);

}
