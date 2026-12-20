package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.indicators.AnalysisChartDTO;
import com.msoft.mbi.data.repositories.BIAnalysisChartRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.AnalysisChartService;
import com.msoft.mbi.model.BIAnalysisChartEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalysisChartServiceImpl implements AnalysisChartService {

    private static final Set<String> CHART_TYPES = Set.of(
            "BAR", "LINE", "AREA", "PIE", "DONUT", "SCATTER", "RADAR", "GAUGE");

    private final BIAnalysisChartRepository charts;
    private final AccessPolicy access;

    @Override
    @Transactional(readOnly = true)
    public List<AnalysisChartDTO> findByAnalysisId(int analysisId) {
        access.requireIndicator(analysisId, false);
        return charts.findByIndicatorIdOrderBySequenceAscIdAsc(analysisId).stream().map(this::toDTO).toList();
    }

    @Override
    @Transactional
    public AnalysisChartDTO create(int analysisId, AnalysisChartDTO dto) {
        access.requireIndicator(analysisId, true);
        validate(dto);

        BIAnalysisChartEntity entity = new BIAnalysisChartEntity();
        entity.setIndicatorId(analysisId);
        entity.setSequence(dto.getSequence() != null
                ? dto.getSequence()
                : charts.findByIndicatorId(analysisId).size() + 1);
        apply(entity, dto);

        return toDTO(charts.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public AnalysisChartDTO update(int analysisId, long chartId, AnalysisChartDTO dto) {
        access.requireIndicator(analysisId, true);
        validate(dto);

        BIAnalysisChartEntity entity = find(analysisId, chartId);
        if (dto.getSequence() != null) {
            entity.setSequence(dto.getSequence());
        }
        apply(entity, dto);

        return toDTO(charts.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public void delete(int analysisId, long chartId) {
        access.requireIndicator(analysisId, true);
        charts.delete(find(analysisId, chartId));
    }

    private BIAnalysisChartEntity find(int analysisId, long chartId) {
        BIAnalysisChartEntity entity = charts.findById(chartId)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Chart not found: " + chartId));
        if (entity.getIndicatorId() != analysisId) {
            throw new jakarta.persistence.EntityNotFoundException("Chart not found: " + chartId);
        }
        return entity;
    }

    private static void validate(AnalysisChartDTO dto) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank()) {
            throw new IllegalArgumentException("The chart name is required");
        }
        if (dto.getName().trim().length() > 100) {
            throw new IllegalArgumentException("The chart name must have at most 100 characters");
        }
        if (dto.getChartType() == null || !CHART_TYPES.contains(dto.getChartType())) {
            throw new IllegalArgumentException("Invalid chart type");
        }
        if (dto.getSeriesFieldIds() == null || dto.getSeriesFieldIds().isEmpty()) {
            throw new IllegalArgumentException("Select at least one series field");
        }
        if (dto.getRowLimit() != null && (dto.getRowLimit() < 1 || dto.getRowLimit() > 1000)) {
            throw new IllegalArgumentException("The row limit must be between 1 and 1000");
        }
    }

    private void apply(BIAnalysisChartEntity entity, AnalysisChartDTO dto) {
        entity.setName(dto.getName().trim());
        entity.setChartType(dto.getChartType());
        entity.setCategoryFieldId(dto.getCategoryFieldId());
        entity.setSeriesFieldIds(dto.getSeriesFieldIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
        entity.setStacked(dto.isStacked());
        entity.setRowLimit(dto.getRowLimit());
        entity.setShowLegend(dto.isShowLegend());
    }

    private AnalysisChartDTO toDTO(BIAnalysisChartEntity entity) {
        AnalysisChartDTO dto = new AnalysisChartDTO();
        dto.setId(entity.getId());
        dto.setIndicatorId(entity.getIndicatorId());
        dto.setName(entity.getName());
        dto.setChartType(entity.getChartType());
        dto.setCategoryFieldId(entity.getCategoryFieldId());
        dto.setSeriesFieldIds(entity.getSeriesFieldIds() == null || entity.getSeriesFieldIds().isBlank()
                ? List.of()
                : java.util.Arrays.stream(entity.getSeriesFieldIds().split(","))
                        .map(String::trim)
                        .filter(value -> !value.isEmpty())
                        .map(Integer::valueOf)
                        .toList());
        dto.setStacked(entity.isStacked());
        dto.setRowLimit(entity.getRowLimit());
        dto.setShowLegend(entity.isShowLegend());
        dto.setSequence(entity.getSequence());
        return dto;
    }
}
