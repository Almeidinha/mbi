package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.dashboard.DashboardDTO;
import com.msoft.mbi.data.api.dtos.dashboard.DashboardItemDTO;
import com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionsDTO;

import java.util.List;

public interface DashboardService {

    List<DashboardDTO> findAll();

    DashboardDTO findById(int id);

    DashboardDTO create(DashboardDTO dto);

    DashboardDTO update(int id, DashboardDTO dto);

    /** Replaces the whole layout of the dashboard. */
    DashboardDTO saveItems(int id, List<DashboardItemDTO> items);

    void delete(int id);

    DashboardPermissionsDTO getPermissions(int id);

    DashboardPermissionsDTO savePermissions(int id, DashboardPermissionsDTO permissions);
}
