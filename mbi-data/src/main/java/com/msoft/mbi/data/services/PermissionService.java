package com.msoft.mbi.data.services;

public interface PermissionService {

    /** Sets the permission bitmask for a user on an interface (creates the row if absent). */
    void updateUserInterfacePermission(int userId, int interfaceId, int permissionLevel);

    /** Sets the permission bitmask for a user group on an interface (creates the row if absent). */
    void updateGroupInterfacePermission(int userGroupId, int interfaceId, int permissionLevel);
}
