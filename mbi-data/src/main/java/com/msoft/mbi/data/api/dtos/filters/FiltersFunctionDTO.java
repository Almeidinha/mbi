package com.msoft.mbi.data.api.dtos.filters;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Sequence (ranking) and accumulated filters applied to calculated values. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FiltersFunctionDTO {

    private List<FilterFunctionDTO> filters;
}
