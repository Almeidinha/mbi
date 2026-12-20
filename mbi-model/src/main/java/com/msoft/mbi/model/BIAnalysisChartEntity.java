package com.msoft.mbi.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "bi_analysis_chart", schema = "biserver", catalog = "biserver")
public class BIAnalysisChartEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Basic
    @Column(name = "indicator_id", nullable = false)
    private int indicatorId;

    @Basic
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Basic
    @Column(name = "chart_type", nullable = false, length = 30)
    private String chartType;

    @Basic
    @Column(name = "category_field_id")
    private Integer categoryFieldId;

    /** Comma-separated analysis field ids used as series. */
    @Basic
    @Column(name = "series_field_ids", length = 500)
    private String seriesFieldIds;

    @Basic
    @Column(name = "stacked")
    private boolean stacked;

    @Basic
    @Column(name = "row_limit")
    private Integer rowLimit;

    @Basic
    @Column(name = "show_legend")
    private boolean showLegend;

    @Basic
    @Column(name = "sequence")
    private Integer sequence;
}
