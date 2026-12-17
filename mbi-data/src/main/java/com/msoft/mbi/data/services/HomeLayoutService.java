package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.HomeLayoutDTO;

public interface HomeLayoutService {

    /** Layout for the current user's company, or null when none is configured. */
    HomeLayoutDTO getLayout();

    /** Saves the company-wide layout (admin only). */
    void saveLayout(HomeLayoutDTO dto);
}
