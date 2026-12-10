package com.msoft.mbi.data.api.dtos.user;

/** Public summary deliberately holds no credential and no persistence proxy. */
public final class UserSummarySnapshot implements BIUserSummary {
    private final String email;
    private final boolean active;
    private final String roleCode;

    public UserSummarySnapshot(String email, boolean active, String roleCode) {
        this.email = email;
        this.active = active;
        this.roleCode = roleCode;
    }
    @Override public String getEmail() { return email; }
    @Override @com.fasterxml.jackson.annotation.JsonIgnore public String getPassword() { return null; }
    @Override public boolean getIsActive() { return active; }
    @Override public UserGroup getBiUserGroupByUserGroup() { return () -> roleCode; }
}
