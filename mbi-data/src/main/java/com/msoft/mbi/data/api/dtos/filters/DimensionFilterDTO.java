package com.msoft.mbi.data.api.dtos.filters;

import com.msoft.mbi.data.api.dtos.indicators.FieldDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DimensionFilterDTO {

    private ArrayList<DimensionFilterDTO> filters;
    private String connector;
    private ConditionDTO condition;
    private BIMacroDTO macro;
    private String macroIncrement = "";
    private FieldDTO macroField;
    private boolean drillDown = false;

}
