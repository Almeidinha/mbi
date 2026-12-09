package com.msoft.mbi.data.api.dtos.user;

public interface BIUserSummary {

        String getEmail();
        @com.fasterxml.jackson.annotation.JsonIgnore
        String getPassword();
        boolean getIsActive();

        UserGroup getBiUserGroupByUserGroup();

        interface UserGroup {
            String getRoleCode();
        }

}
