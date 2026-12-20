package com.msoft.mbi.data.api.dtos.dashboard;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One analysis (or one of its graphs) placed on a dashboard. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DashboardItemDTO {

    private int indicatorId;
    /** 0 renders the analysis table, otherwise the id of one of its charts. */
    private int graphId;
    private int leftCoords;
    private int topCoords;
    private int windowWidth;
    private int windowHeight;
}
