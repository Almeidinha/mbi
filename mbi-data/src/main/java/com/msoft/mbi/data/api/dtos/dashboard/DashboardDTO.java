package com.msoft.mbi.data.api.dtos.dashboard;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** A dashboard (legacy "panel") with its placed analyses/graphs. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DashboardDTO {

    private Integer id;
    private String name;
    private List<DashboardItemDTO> items;
}
