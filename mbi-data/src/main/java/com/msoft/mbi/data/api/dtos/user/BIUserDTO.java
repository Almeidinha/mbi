package com.msoft.mbi.data.api.dtos.user;

import com.msoft.mbi.data.api.dtos.BIAccessRestrictionInterfaceDTO;
import com.msoft.mbi.data.api.dtos.BaseDTO;
import com.msoft.mbi.model.BICompanyEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "User data transfer object")
public class BIUserDTO extends BaseDTO {

    @Schema(description = "Optimistic lock version", example = "1")
    private Long version;

    @Schema(description = "User ID", example = "9102")
    private Integer id;

    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    @lombok.ToString.Exclude
    @Schema(description = "Password (write-only, never returned in responses)", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String password;

    @Schema(description = "User group ID", example = "1")
    private Integer userGroupId;

    @Schema(description = "First name", example = "John")
    private String firstName;

    @Schema(description = "Last name", example = "Doe")
    private String lastName;

    @Schema(description = "Email address", example = "john.doe@example.com")
    private String email;

    @Schema(description = "Whether the user is an administrator")
    private Boolean isAdmin;

    @Schema(description = "Whether the user is active")
    private Boolean isActive;

    @Schema(description = "Default panel ID")
    private Integer defaultPanel;

    @Schema(description = "Company ID", example = "9001")
    private Integer biCompanyId;

    @Schema(description = "User group details")
    private BIUserGroupDTO userGroup;

    @Schema(description = "User interface permissions")
    private List<BIUserInterfaceDTO> userInterface;

    @Schema(description = "Access restriction interfaces")
    private List<BIAccessRestrictionInterfaceDTO> accessRestrictionInterface;
}
