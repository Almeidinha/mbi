package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.filters.*;
import com.msoft.mbi.data.api.data.indicator.Field;
import com.msoft.mbi.data.api.data.indicator.Indicator;
import com.msoft.mbi.data.api.data.inputs.FilterBuilderInput;
import com.msoft.mbi.data.api.dtos.filters.FiltersDTO;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.api.mapper.filters.FiltersMapper;
import com.msoft.mbi.data.api.mapper.indicators.FieldMapper;
import com.msoft.mbi.data.api.mapper.indicators.IndicatorMapper;
import com.msoft.mbi.data.services.BIIndService;
import com.msoft.mbi.data.services.FiltersService;
import com.msoft.mbi.model.BIDimensionFilterEntity;
import com.msoft.mbi.model.BIIndEntity;
import com.msoft.mbi.model.BIMetricFilterEntity;
import com.msoft.mbi.model.BISqlMetricFiltersEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Log4j2
@Service
@org.springframework.transaction.annotation.Transactional
@RequiredArgsConstructor
public class FiltersServiceImpl implements FiltersService {

    private final com.msoft.mbi.data.security.AccessPolicy access;
    private final BIIndService indService;
    private final IndicatorMapper indicatorMapper;
    private final FiltersMapper filtersMapper;
    private final FieldMapper fieldMapper;
    private final com.msoft.mbi.data.services.IndicatorRevision revisions;

    @Override
    public FiltersDTO getFiltersDTO(Integer id) throws BIException {

        IndicatorDTO dto = this.indService.getBIIndLogicDTO(id);
        com.msoft.mbi.data.query.ReportInputValidator.validateForMapping(dto);
        Indicator ind = this.indicatorMapper.dtoToIndicator(dto);

        FiltersDTO result = this.filtersMapper.filterToDTO(ind.getFilters());
        if (result != null) {
            result.setVersion(dto.getVersion());
            result.setFiltersFunction(buildFiltersFunctionDTO(ind.getFiltersFunction()));
        }
        return result;
    }

    public FiltersDTO getFiltersDTOFromDTO(Integer id, IndicatorDTO dto) throws BIException {
        access.requireIndicator(id, false);
        if (dto != null) access.requireAdmin();

        dto = Optional.ofNullable(dto).orElseGet(() -> this.indService.getBIIndLogicDTO(id));
        com.msoft.mbi.data.query.ReportInputValidator.validateForMapping(dto);
        Indicator ind = this.indicatorMapper.dtoToIndicator(dto);

        FiltersDTO result = this.filtersMapper.filterToDTO(ind.getFilters());
        if (result != null) {
            result.setVersion(dto.getVersion());
            result.setFiltersFunction(buildFiltersFunctionDTO(ind.getFiltersFunction()));
        }
        return result;
    }

    private com.msoft.mbi.data.api.dtos.filters.FiltersFunctionDTO buildFiltersFunctionDTO(FiltersFunction filtersFunction) {
        com.msoft.mbi.data.api.dtos.filters.FiltersFunctionDTO dto = new com.msoft.mbi.data.api.dtos.filters.FiltersFunctionDTO();
        java.util.List<com.msoft.mbi.data.api.dtos.filters.FilterFunctionDTO> filters = new java.util.ArrayList<>();
        if (filtersFunction != null && filtersFunction.getFilters() != null) {
            for (FilterFunction filter : filtersFunction.getFilters()) {
                if (filter == null || filter.getOperator() == null) continue;
                com.msoft.mbi.data.api.dtos.filters.FilterFunctionDTO filterDto = new com.msoft.mbi.data.api.dtos.filters.FilterFunctionDTO();
                filterDto.setType(filter.getType());
                filterDto.setOperator(new com.msoft.mbi.data.api.dtos.filters.OperatorDTO(
                        filter.getOperator().getSymbol(), filter.getOperator().getDescription()));
                filterDto.setValue(filter.getValue());
                if (filter instanceof FilterSequence sequence) {
                    filterDto.setRanking(sequence.isRanking());
                }
                if (filter instanceof FilterAccumulated accumulated && accumulated.getField() != null) {
                    filterDto.setField(this.fieldMapper.FieldToDTO(accumulated.getField()));
                }
                filters.add(filterDto);
            }
        }
        dto.setFilters(filters);
        return dto;
    }

    private void updateFiltersFunction(BIIndEntity entity, com.msoft.mbi.data.api.dtos.filters.FiltersFunctionDTO dto) {
        String sequenceOperator = null;
        String sequenceValue = null;
        Integer accumulatedFieldId = null;
        String accumulatedOperator = null;
        String accumulatedValue = null;

        for (com.msoft.mbi.data.api.dtos.filters.FilterFunctionDTO filter : Optional.ofNullable(dto.getFilters()).orElse(java.util.List.of())) {
            if (filter == null || filter.getOperator() == null) continue;
            if (filter.getType() == FilterFunction.SEQUENCE_FILTER) {
                sequenceOperator = filter.getOperator().getSymbol();
                sequenceValue = filter.getValue();
            } else if (filter.getType() == FilterFunction.ACCUMULATED_FILTER) {
                accumulatedOperator = filter.getOperator().getSymbol();
                accumulatedValue = filter.getValue();
                accumulatedFieldId = filter.getField() == null ? null : filter.getField().getFieldId();
            }
        }

        entity.setSeqFilterOperator(sequenceOperator);
        entity.setSeqFilterValue(sequenceValue);
        entity.setAccFilterFieldId(accumulatedFieldId);
        entity.setAccFilterOperator(accumulatedOperator);
        entity.setAccFilterValue(accumulatedValue);
    }

    private void updateDimensionFilter(BIIndEntity entity, DimensionFilter dimensionFilter) {
        if (dimensionFilter == null) {
            entity.setBiDimensionFilter(null);
        } else {
            String trimmedSqlText = dimensionFilter.toString().trim();
            if (entity.getBiDimensionFilter() == null) {
                entity.setBiDimensionFilter(BIDimensionFilterEntity.builder().sqlText(trimmedSqlText).build());
            } else {
                entity.getBiDimensionFilter().setSqlText(trimmedSqlText);
            }
        }
    }

    private void updateMetricFilters(BIIndEntity entity, MetricFilters metricFilters) {
        if (metricFilters == null || metricFilters.isEmpty()) {
            entity.setBiIndMetricFilter(null);
        } else {
            String trimmedSqlText = metricFilters.toStringWithCode().trim();
            if (entity.getBiIndMetricFilter() == null) {
                entity.setBiIndMetricFilter(BIMetricFilterEntity.builder().sqlText(trimmedSqlText).build());
            } else {
                entity.getBiIndMetricFilter().setSqlText(trimmedSqlText);
            }
        }
    }

    private void updateMetricSqlFilter(BIIndEntity entity, MetricSqlFilter metricSqlFilter) {
        if (metricSqlFilter == null || metricSqlFilter.isEmpty()) {
            entity.setBiIndSqlMetricFilter(null);
        } else {
            String trimmedSqlText = metricSqlFilter.toStringWithCode().trim();
            if (entity.getBiIndSqlMetricFilter() == null) {
                entity.setBiIndSqlMetricFilter(BISqlMetricFiltersEntity.builder().sqlText(trimmedSqlText).build());
            } else {
                entity.getBiIndSqlMetricFilter().setSqlText(trimmedSqlText);
            }
        }
    }

    @Override
    public void updateIndFilters(Integer id, FiltersDTO dto) {
        access.requireAdmin();
        BIIndEntity current = access.requireIndicator(id, true);
        if (dto != null) com.msoft.mbi.data.security.Versions.requireCurrent(dto.getVersion(), current.getVersion());
        com.msoft.mbi.data.query.ReportInputValidator.validateFilters(dto);
        Filters filters = this.filtersMapper.dtoToFilter(dto);

        if (filters != null) {
            BIIndEntity entity = revisions.touch(id);

            updateDimensionFilter(entity, filters.getDimensionFilter());
            updateMetricFilters(entity, filters.getMetricFilters());
            updateMetricSqlFilter(entity, filters.getMetricSqlFilter());
            if (dto.getFiltersFunction() != null) {
                updateFiltersFunction(entity, dto.getFiltersFunction());
            }

            this.indService.save(entity);
        }
    }

    @Override
    public FiltersDTO buildFilters(FilterBuilderInput filterBuilderInput) throws BIException {
        com.msoft.mbi.data.query.ReportInputValidator.validateFilterInput(filterBuilderInput);
        if (filterBuilderInput.getValue() == null || filterBuilderInput.getOperator() == null || filterBuilderInput.getLink() == null
                || filterBuilderInput.getField().getFieldType() == null || filterBuilderInput.getField().getDataType() == null)
            throw new IllegalArgumentException("Filter value, operator, link and field type are required");
        FilterBuilder builder = new FilterBuilder();

        Filters filters = this.filtersMapper.dtoToFilter(filterBuilderInput.getFilters());

        builder.addFilter(
                filters,
                this.fieldMapper.dtoToField(filterBuilderInput.getField()),
                filterBuilderInput.getOperator(),
                filterBuilderInput.getValue(),
                filterBuilderInput.getLink(),
                filterBuilderInput.getConnector());

        FiltersDTO result = this.filtersMapper.filterToDTO(filters);
        if (result != null) result.setVersion(filterBuilderInput.getFilters().getVersion());
        return result;
    }

    @Override
    public FiltersDTO removeFilter(FilterBuilderInput input) {
        com.msoft.mbi.data.query.ReportInputValidator.validateFilterInput(input);
        if (input.getLink().startsWith("3")) throw new IllegalArgumentException("Function filter removal is unsupported");
        FilterBuilder builder = new FilterBuilder();
        Filters filters = this.filtersMapper.dtoToFilter(input.getFilters());
        try {
            Field field = fieldMapper.dtoToField(input.getField());
            builder.removeFilterByLink(filters, null, field, input);
            FiltersDTO result = this.filtersMapper.filterToDTO(filters);
            if (result != null) result.setVersion(input.getFilters().getVersion());
            return result;
        } catch (BIException | IndexOutOfBoundsException exception) {
            throw new IllegalArgumentException("Invalid filter", exception);
        }
    }
}
