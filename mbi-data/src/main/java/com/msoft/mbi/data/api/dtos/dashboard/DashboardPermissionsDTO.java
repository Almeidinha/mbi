package com.msoft.mbi.data.api.dtos.dashboard;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Users and groups allowed to see (and optionally edit) a dashboard. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DashboardPermissionsDTO {

    private List<DashboardPermissionDTO> users;
    private List<DashboardPermissionDTO> groups;
}
