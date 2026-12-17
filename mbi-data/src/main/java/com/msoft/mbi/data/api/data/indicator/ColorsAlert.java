package com.msoft.mbi.data.api.data.indicator;

import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Color-alert configuration attached to an indicator.
 * Rendering concerns live in the frontend; this is only the data model.
 */
@Setter
public class ColorsAlert {

    private List<ColorAlert> colorAlertList;

    public List<ColorAlert> getColorAlertList() {
        if (colorAlertList == null) {
            colorAlertList = new ArrayList<>();
        }
        return colorAlertList;
    }
}
