package com.msoft.mbi.data.api.mapper.indicators;


import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.filters.*;
import com.msoft.mbi.data.api.data.indicator.Indicator;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.api.mapper.filters.FiltersMapper;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(componentModel = "spring",
        uses = {FiltersMapper.class, PartialTotalizationsMapper.class, FieldMapper.class}
)
public interface IndicatorMapper {

    IndicatorMapper INDICATOR_MAPPER = Mappers.getMapper(IndicatorMapper.class);

    IndicatorDTO indicatorToDTO(Indicator entity);

    @Mappings({
            @Mapping(target = "fields", dependsOn = {"code"}),
            @Mapping(target = "filters", dependsOn = {"fields", "code"}),
            @Mapping(target = "dimensionFilters", dependsOn = {"fields", "filters"}),
            @Mapping(target = "metricSqlFilters", dependsOn = {"fields", "filters"}),
            @Mapping(target = "metricFilters", dependsOn = {"fields", "filters"}),
    })
    Indicator dtoToIndicator(IndicatorDTO dto) throws BIException;

    /**
     * Sequence (ranking) and accumulated filters are stored as flat analysis
     * settings; rebuild the domain objects the cube consumes.
     */
    default com.msoft.mbi.data.api.data.filters.FiltersFunction filtersFunctionDTOToDomain(
            com.msoft.mbi.data.api.dtos.filters.FiltersFunctionDTO dto) {
        com.msoft.mbi.data.api.data.filters.FiltersFunction filtersFunction =
                new com.msoft.mbi.data.api.data.filters.FiltersFunction();
        if (dto == null || dto.getFilters() == null) {
            return filtersFunction;
        }
        for (com.msoft.mbi.data.api.dtos.filters.FilterFunctionDTO filter : dto.getFilters()) {
            if (filter == null || filter.getOperator() == null || filter.getOperator().getSymbol() == null) {
                continue;
            }
            com.msoft.mbi.data.api.data.indicator.Operator operator =
                    new com.msoft.mbi.data.api.data.indicator.Operator(filter.getOperator().getSymbol());
            if (filter.getType() == com.msoft.mbi.data.api.data.filters.FilterFunction.SEQUENCE_FILTER) {
                filtersFunction.addFilter(new com.msoft.mbi.data.api.data.filters.FilterSequence(operator, filter.getValue()));
            } else if (filter.getType() == com.msoft.mbi.data.api.data.filters.FilterFunction.ACCUMULATED_FILTER) {
                com.msoft.mbi.data.api.data.indicator.Field field = filter.getField() == null
                        ? null : FieldMapper.FIELD_MAPPER.dtoToField(filter.getField());
                filtersFunction.addFilter(new com.msoft.mbi.data.api.data.filters.FilterAccumulated(operator, filter.getValue(), field));
            }
        }
        return filtersFunction;
    }

    List<IndicatorDTO> indicatorListToDTO(List<Indicator> indicators);

    @Mappings({
            @Mapping(target = "fields", dependsOn = {"code"}),
            @Mapping(target = "filters", dependsOn = {"fields", "code"}),
            @Mapping(target = "dimensionFilters", dependsOn = {"fields", "filters"}),
            @Mapping(target = "metricSqlFilters", dependsOn = {"fields", "filters"}),
            @Mapping(target = "metricFilters", dependsOn = {"fields", "filters"}),
    })
    List<Indicator> setDTOToIndicatorList(List<IndicatorDTO> dtos);

}
