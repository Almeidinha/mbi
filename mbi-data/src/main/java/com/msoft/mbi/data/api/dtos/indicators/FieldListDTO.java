package com.msoft.mbi.data.api.dtos.indicators;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Compact view of a report field for list endpoints; avoids over-fetching the full FieldDTO. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FieldListDTO {

    private Integer fieldId;

    private Integer indicatorId;

    private String name;

    private String title;

    private String fieldType;

    private String dataType;

    private Integer visualizationSequence;

    private String defaultField;

    private String aggregationType;
}
