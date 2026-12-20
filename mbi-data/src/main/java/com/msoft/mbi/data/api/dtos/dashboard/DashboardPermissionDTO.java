package com.msoft.mbi.data.api.dtos.dashboard;

/** A user or group grant on a dashboard; canEdit only applies to groups. */
public record DashboardPermissionDTO(Integer id, String name, boolean canEdit) {
}
