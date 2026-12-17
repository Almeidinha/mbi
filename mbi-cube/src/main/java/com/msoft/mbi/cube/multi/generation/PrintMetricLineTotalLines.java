package com.msoft.mbi.cube.multi.generation;

import java.util.ArrayList;
import java.util.List;

import com.msoft.mbi.cube.multi.Cube;
import com.msoft.mbi.cube.multi.coloralertcondition.ColorAlertConditionsMetrica;
import com.msoft.mbi.cube.multi.dimension.Dimension;
import com.msoft.mbi.cube.multi.metrics.MetricMetaData;
import com.msoft.mbi.cube.multi.metrics.calculated.MetricCalculatedAVParticipationMetaData;
import com.msoft.mbi.cube.multi.metrics.calculated.MetricCalculatedAccParticipationAVMetaData;
import com.msoft.mbi.cube.multi.metrics.calculated.MetricCalculatedFunctionMetaData;

public class PrintMetricLineTotalLines extends MetricLinePrinter {

    private final boolean applyCellMetricAlerts;

    public PrintMetricLineTotalLines(List<MetricMetaData> metrics, List<String> functions) {
        super(metrics, CalculoSumarizacaoTipoSomatorio.getInstance(), MetricMetaData.TOTAL_AV);
        this.applyCellMetricAlerts = functions.contains(MetricMetaData.TOTAL_AV);
    }

    @Override
    public void printMetricValues(Dimension dimensionLine, Dimension previousDimensionLine, Dimension dimensionColumn, String cellProperty, Printer printer, Cube cube, String lineType) {
        for (MetricMetaData metaData : this.metricMetaData) {
            if (metaData.isTotalLines()) {
                this.printMetricValue(metaData, cellProperty, dimensionLine, previousDimensionLine, dimensionColumn, printer, cube, lineType);
            } else if (isVerticalAnalysisMetric(metaData)) {
                // A participation column totals to 100%: the grand total is
                // 100% of itself. The generic total path cannot resolve the
                // line context of a calculated metric, so compute it directly.
                printer.printMetricValue(cellProperty, 100.0, metaData);
            } else {
                printer.printColumn(cellProperty, printer.getEmptyValue());
            }
        }
    }

    private static boolean isVerticalAnalysisMetric(MetricMetaData metaData) {
        if (!(metaData instanceof MetricCalculatedFunctionMetaData calculated)) {
            return false;
        }
        String function = calculated.getFieldFunction();
        // Only true participation (%) columns total to 100%. The accumulated
        // value AV column holds absolute values; its last line already is the
        // grand total, so an extra total cell would be redundant.
        return MetricCalculatedAVParticipationMetaData.AV.equals(function)
                || MetricCalculatedAccParticipationAVMetaData.ACC_PARTICIPATION_AV.equals(function);
    }

    @Override
    protected List<ColorAlertConditionsMetrica> getMetricColorAlerts(MetricMetaData metaData) {
        List<ColorAlertConditionsMetrica> result = new ArrayList<>();
        if (this.applyCellMetricAlerts) {
            result = super.getMetricColorAlerts(metaData);
        }
        return result;
    }

}
