package com.msoft.mbi.data.api.dtos.indicators;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PartialTotalizationDTO {

    private FieldDTO field;
    private Object[][] values;

    private double partialTotalization;
    private int sequence;
}
