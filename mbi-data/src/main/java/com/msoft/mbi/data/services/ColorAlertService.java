package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.indicators.ColorAlertDTO;

import java.util.List;

public interface ColorAlertService {

    List<ColorAlertDTO> findByAnalysisId(int analysisId);

    ColorAlertDTO create(int analysisId, ColorAlertDTO dto);

    ColorAlertDTO update(int analysisId, int sequence, ColorAlertDTO dto);

    void delete(int analysisId, int sequence);
}
