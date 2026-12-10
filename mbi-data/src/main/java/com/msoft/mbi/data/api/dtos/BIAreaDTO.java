package com.msoft.mbi.data.api.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.Date;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BIAreaDTO extends BaseDTO {

    private Integer id;

    private Integer version;

    private Integer companyId;

    private String description;
}
