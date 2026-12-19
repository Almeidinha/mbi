package com.msoft.mbi.data.api.dtos.indicators.entities;

import lombok.Data;

/**
 * Partial update for an analysis field: only non-null properties are applied.
 * {@code columnWidth} uses 0 as the "clear to auto" sentinel.
 */
@Data
public class BIAnalysisFieldPatchDTO {

    private BiAnalysisFieldIdDTO id;

    /** Optional optimistic-lock version; legacy clients may omit it. */
    private Long version;

    private String title;
    private String name;
    private String fieldType;
    private String dataType;
    private String defaultField;
    private String aggregationType;
    private Integer columnWidth;
    private String columnAlignment;
    private String dateMask;
    private Integer delegateOrder;
    private Integer filterSequence;
    private Boolean drillDown;
}
