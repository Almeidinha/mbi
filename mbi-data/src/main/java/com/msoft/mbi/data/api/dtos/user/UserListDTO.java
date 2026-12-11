package com.msoft.mbi.data.api.dtos.user;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Compact view of a user for list endpoints; avoids over-fetching the full BIUserDTO. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserListDTO {

    private Integer id;

    private String firstName;

    private String lastName;

    private String email;

    private Boolean isActive;

    private Integer userGroupId;

    private String userGroupName;

    private Boolean isAdmin;
}
