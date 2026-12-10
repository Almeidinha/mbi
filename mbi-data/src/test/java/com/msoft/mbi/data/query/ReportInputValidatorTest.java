package com.msoft.mbi.data.query;

import com.msoft.mbi.cube.limits.ReportLimitException;
import com.msoft.mbi.data.api.dtos.filters.*;
import com.msoft.mbi.data.api.dtos.indicators.FieldDTO;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ReportInputValidatorTest {
    @Test void rejectsIndirectFieldCyclesBeforeRecursiveMapping() {
        FieldDTO first = new FieldDTO();
        FieldDTO second = new FieldDTO();
        first.setDependentCalculatedFields(List.of(second));
        second.setDependentCalculatedFields(List.of(first));
        assertThrows(IllegalArgumentException.class, () -> ReportInputValidator.validateFields(List.of(first)));
    }

    @Test void permitsOrdinarySharedDependencies() {
        FieldDTO shared = new FieldDTO();
        FieldDTO parent = new FieldDTO();
        parent.setDependentCalculatedFields(List.of(shared, shared));
        assertDoesNotThrow(() -> ReportInputValidator.validateFields(List.of(parent, shared)));
    }

    @Test void boundsExpandedMappingWorkForSmallSharedGraphs() {
        FieldDTO field = new FieldDTO();
        for (int i = 0; i < 12; i++) {
            FieldDTO parent = new FieldDTO();
            parent.setDependentCalculatedFields(List.of(field, field));
            field = parent;
        }
        FieldDTO root = field;
        assertThrows(ReportLimitException.class, () -> ReportInputValidator.validateFields(List.of(root)));
    }

    @Test void boundsDepthAndRejectsNullFields() {
        FieldDTO root = new FieldDTO();
        FieldDTO child = root;
        for (int i = 0; i < 33; i++) {
            FieldDTO next = new FieldDTO();
            child.setDependentCalculatedFields(List.of(next));
            child = next;
        }
        assertThrows(ReportLimitException.class, () -> ReportInputValidator.validateFields(List.of(root)));
        assertThrows(IllegalArgumentException.class, () -> ReportInputValidator.validateFields(Arrays.asList((FieldDTO) null)));
    }

    @Test void boundsFilterTreesAndLiteralValuesBeforeMapping() {
        DimensionFilterDTO dimension = new DimensionFilterDTO();
        dimension.setFilters(new ArrayList<>(List.of(dimension)));
        FiltersDTO filters = new FiltersDTO();
        filters.setDimensionFilter(dimension);
        assertThrows(ReportLimitException.class, () -> ReportInputValidator.validateFilters(filters));
        dimension.setFilters(null);
        ConditionDTO condition = new ConditionDTO();
        condition.setParameterValues(List.of("x".repeat(16_385)));
        dimension.setCondition(condition);
        assertThrows(ReportLimitException.class, () -> ReportInputValidator.validateFilters(filters));
        condition.setParameterValues(Collections.nCopies(2001, "x"));
        assertThrows(ReportLimitException.class, () -> ReportInputValidator.validateFilters(filters));
    }

    @Test void rejectsNestedLegacyValuesAndIncompleteBuilderInputs() {
        ConditionDTO condition = new ConditionDTO();
        condition.setValuesMap(Map.of(1, Map.of("nested", "data")));
        DimensionFilterDTO dimension = new DimensionFilterDTO();
        dimension.setCondition(condition);
        FiltersDTO filters = new FiltersDTO();
        filters.setDimensionFilter(dimension);
        assertThrows(IllegalArgumentException.class, () -> ReportInputValidator.validateFilters(filters));
        assertThrows(IllegalArgumentException.class, () -> ReportInputValidator.validateFilterInput(null));
        var input = new com.msoft.mbi.data.api.data.inputs.FilterBuilderInput();
        input.setFilters(new FiltersDTO()); input.setField(new FieldDTO());
        input.setLink("1-".repeat(10_000) + "1");
        assertThrows(IllegalArgumentException.class, () -> ReportInputValidator.validateFilterInput(input));
    }
    @Test void filterMappingAllowsEmptyIndicatorsWhileReportExecutionStillRequiresFields() {
        var indicator = new com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO();
        assertDoesNotThrow(() -> ReportInputValidator.validateForMapping(indicator));
        assertThrows(ReportLimitException.class, () -> ReportInputValidator.validate(indicator));
    }
}
