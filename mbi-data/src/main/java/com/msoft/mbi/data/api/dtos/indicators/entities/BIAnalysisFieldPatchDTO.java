package com.msoft.mbi.data.api.dtos.indicators.entities;

import lombok.Data;

/**
 * Partial update for an analysis field: only non-null properties are applied.
 * <p>
 * {@code columnWidth} is the exception: it is always applied, because the UI
 * must be able to clear it back to "auto" and therefore always sends it
 * (explicit null = auto).
 */
@Data
public class BIAnalysisFieldPatchDTO {

    private BiAnalysisFieldIdDTO id;

    /** Optional optimistic-lock version; legacy clients may omit it. */
    private Long version;

    private String title;
    private String fieldType;
    private String dataType;
    private String defaultField;
    private Integer columnWidth;
    private String columnAlignment;
    private String dateMask;
    private Integer delegateOrder;
    private Integer filterSequence;
    private Boolean drillDown;
}
