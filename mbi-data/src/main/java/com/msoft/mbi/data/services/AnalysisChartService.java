package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.indicators.AnalysisChartDTO;

import java.util.List;

public interface AnalysisChartService {

    List<AnalysisChartDTO> findByAnalysisId(int analysisId);

    AnalysisChartDTO create(int analysisId, AnalysisChartDTO dto);

    AnalysisChartDTO update(int analysisId, long chartId, AnalysisChartDTO dto);

    void delete(int analysisId, long chartId);
}
