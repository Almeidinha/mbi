package com.msoft.mbi.data.api.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "BI area data transfer object")
public class BIAreaDTO extends BaseDTO {

    @Schema(description = "Area ID", example = "9001")
    private Integer id;

    @Schema(description = "Optimistic lock version", example = "1")
    private Integer version;

    @Schema(description = "Company ID", example = "9001")
    private Integer companyId;

    @Schema(description = "Area description", example = "Sales Area")
    private String description;
}
