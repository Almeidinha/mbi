package com.msoft.mbi.data.api.dtos.indicators;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** A chart configured on an analysis (many per analysis). */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AnalysisChartDTO {

    private Long id;
    private int indicatorId;
    private String name;
    /** BAR, LINE, AREA, PIE, DONUT, SCATTER, RADAR or GAUGE. */
    private String chartType;
    /** Analysis field used as the category (X) axis. */
    private Integer categoryFieldId;
    /** Analysis fields used as series. */
    private List<Integer> seriesFieldIds;
    private boolean stacked;
    private Integer rowLimit;
    private boolean showLegend;
    private Integer sequence;
}
