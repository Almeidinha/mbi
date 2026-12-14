package com.msoft.mbi.data.api.dtos;

/** Request body for updating an interface permission level (bitmask of action weights). */
public record PermissionLevelDTO(int permissionLevel) {
}
