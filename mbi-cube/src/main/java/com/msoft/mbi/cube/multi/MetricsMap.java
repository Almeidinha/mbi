package com.msoft.mbi.cube.multi;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import com.msoft.mbi.cube.multi.dimension.Dimension;
import com.msoft.mbi.cube.multi.dimension.DimensionNullColumn;
import com.msoft.mbi.cube.multi.dimension.DimensionLineNull;
import com.msoft.mbi.cube.multi.metrics.Metric;
import com.msoft.mbi.cube.multi.metrics.MetricMetaData;
import com.msoft.mbi.cube.multi.metrics.additive.MetricAditive;
import com.msoft.mbi.cube.multi.metrics.additive.MetricAdditiveMetaData;
import com.msoft.mbi.cube.multi.metrics.calculated.MetricCalculated;
import com.msoft.mbi.cube.multi.metrics.calculated.MetricCalculatedFunctionMetaData;
import com.msoft.mbi.cube.multi.metrics.calculated.MetricCalculatedMetaData;
import com.msoft.mbi.cube.multi.partialtotalization.PartialTotalizationApplyTypeSoma;

public class MetricsMap {

    private final Dimension dimensionNullLine;
    private final Dimension dimensionNullColumn;

    private final Map<String, Map<String, Metric>> metricStringHashMap = new HashMap<>();
    private final Cube cube;

    public MetricsMap(Cube cube) {
        this.cube = cube;
        dimensionNullLine = new DimensionLineNull(cube);
        dimensionNullColumn = new DimensionNullColumn(cube);
    }

    public MetricLine getMetricLine(Dimension dimensionLine, Dimension dimensionColumn) {
        Map<String, Metric> metrics = this.getMetricaMap(dimensionLine, dimensionColumn);
        return new MetricLine(dimensionLine, dimensionColumn, metrics);
    }

    public MetricLine getMetricLine(Dimension dimensionLine) {
        return this.getMetricLine(dimensionLine, dimensionNullColumn);
    }

    public void accumulateMetricLine(Dimension dimension, ResultSet set) throws SQLException {
        this.accumulateMetric(dimension, dimensionNullColumn, set);
    }

    public void accumulateMetricColumn(Dimension dimension, ResultSet set) throws SQLException {
        this.accumulateMetric(dimensionNullLine, dimension, set);
    }

    public void accumulateMetricLineOthers(Dimension dimensionLine, Dimension dimensionLineOthers) {
        this.accumulateMetricOthers(dimensionLine, dimensionLineOthers, dimensionNullColumn);
    }

    public void accumulateMetricColumnOthers(Dimension dimensionColumn) {
        this.accumulateMetricOthers(dimensionNullLine, dimensionNullLine, dimensionColumn);
    }

    public void accumulateMetric(Dimension dimensionLine, Dimension dimensionColumn, ResultSet set) throws SQLException {
        if (this.cube instanceof DefaultCube && (
                dimensionLine.getValue() != null
                        && !dimensionLine.getValue().toString().equalsIgnoreCase("root"))
        ) {
                dimensionLine.setValue(dimensionLine.getValue() + "(*" + set.getRow() + "*)");

        }

        cube.getReportBudget().check();
        String key = this.buildKey(dimensionLine, dimensionColumn);
        Map<String, Metric> mapActualMetrics = new HashMap<>();

        Map<String, Metric> metricMap = this.metricStringHashMap.computeIfAbsent(key, k -> reserveMetricMap());

        MetricLine currentMetricLine = new MetricLine(dimensionLine, dimensionColumn, mapActualMetrics);
        for (MetricAdditiveMetaData additiveMetaData : this.cube.getHierarchyMetricAdditive()) {
            MetricAditive metricAditive;
            String title = additiveMetaData.getTitle();

            metricAditive = (MetricAditive) metricMap.get(title);

            if (metricAditive == null) {
                metricAditive = additiveMetaData.createMetrica();
                metricMap.put(title, metricAditive);
            }

            MetricAditive currentMetricValue = additiveMetaData.createMetrica();
            mapActualMetrics.put(title, currentMetricValue);
            Double value = additiveMetaData.getType().getValue(set, additiveMetaData.getColumn());
            currentMetricValue.add(value);

            metricAditive.add(value);
        }

        MetricCalculated metricCalculated;

        for (MetricCalculatedMetaData calculatedMetaData: this.cube.getHierarchyMetricCalculated()) {
            String title = calculatedMetaData.getTitle();

            metricCalculated = (MetricCalculated) metricMap.get(title);

            if (metricCalculated == null) {
                metricCalculated = calculatedMetaData.createMetrica();
                metricMap.put(title, metricCalculated);
            }
        }

        for (MetricCalculatedMetaData calculatedMetaData : this.cube.getHierarchyMetricCalculated()) {
            String title = calculatedMetaData.getTitle();

            metricCalculated = (MetricCalculated) metricMap.get(title);

            if (!(calculatedMetaData instanceof MetricCalculatedFunctionMetaData)) {
                MetricCalculated currentDataMetric = calculatedMetaData.createMetrica();
                mapActualMetrics.put(title, currentDataMetric);

                MetricLine lineUse = calculatedMetaData.getAggregationApplyOrder().getMetricLineUse(currentMetricLine,
                        this);
                Double valor = metricCalculated.calculate(this, lineUse, null);
                metricCalculated.populateNewValue(valor);

                currentDataMetric.setValue(valor);
            }
        }
    }

    public void accumulateMetricOthers(Dimension dimensionLineToRemove, Dimension dimensionLinesOthers, Dimension dimensionColumn) {
        String otherKeys = this.buildKey(dimensionLinesOthers, dimensionColumn);
        Map<String, Metric> mapMetricOthers = this.metricStringHashMap.computeIfAbsent(otherKeys, k -> reserveMetricMap());

        for (MetricAdditiveMetaData additiveMetaData: this.cube.getHierarchyMetricAdditive()) {
            String title = additiveMetaData.getTitle();
            MetricAditive metric = (MetricAditive) mapMetricOthers.get(title);
            if (metric == null) {
                metric = additiveMetaData.createMetrica();
                mapMetricOthers.put(title, metric);
            }
            PartialTotalizationApplyTypeSoma totalPartialLine = PartialTotalizationApplyTypeSoma.getInstance();
            Double valor = totalPartialLine.calculateValue(dimensionLineToRemove, dimensionColumn, additiveMetaData, this);

            metric.somaValor(valor);
        }


        for (MetricCalculatedMetaData metricaCalculadaMetaData: this.cube.getHierarchyMetricCalculated()) {
            String title = metricaCalculadaMetaData.getTitle();

            MetricCalculated metricCalculated = (MetricCalculated) mapMetricOthers.get(title);

            if (metricCalculated == null) {
                metricCalculated = metricaCalculadaMetaData.createMetrica();
                mapMetricOthers.put(title, metricCalculated);
            }

            if (!(metricaCalculadaMetaData instanceof MetricCalculatedFunctionMetaData)) {
                MetricLine line = new MetricLine(dimensionLinesOthers, this.dimensionNullColumn, mapMetricOthers);
                Double valor = metricCalculated.calculate(this, line, null);
                metricCalculated.setValue(valor);
            }
        }
    }

    public Map<String, Metric> getMetricaMap(Dimension dimensionLine, Dimension dimensionColumn) {
        cube.getReportBudget().check();
        String key = this.buildKey(dimensionLine, dimensionColumn);
        return this.metricStringHashMap.computeIfAbsent(key, k -> {
            Map<String, Metric> metricHashMap = reserveMetricMap();
            for (MetricMetaData metaData : this.cube.getHierarchyMetric()) {
                Metric metric = metaData.createMetrica();
                metricHashMap.put(metaData.getTitle(), metric);
            }
            return metricHashMap;
        });
    }

    private Map<String, Metric> reserveMetricMap() {
        cube.getReportBudget().metricCells(Math.max(1,cube.getHierarchyMetric().size()));
        return new HashMap<>();
    }

    private String buildKey(Dimension dimensionLine, Dimension dimensionColumn) {
        return dimensionLine.getKeyValue() +
                "." +
                dimensionColumn.getKeyValue();
    }

    public void removeMetricLine(Dimension dimensionLine, Dimension dimensionColumn) {
        cube.getReportBudget().check();
        String key = this.buildKey(dimensionLine, dimensionColumn);
        this.metricStringHashMap.remove(key);
    }

    public void removeMetricLine(Dimension dimensionLine) {
        String key = this.buildKey(dimensionLine, dimensionNullColumn);
        this.metricStringHashMap.remove(key);
    }

}
