package com.msoft.mbi.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;


@Getter
@Setter
@EqualsAndHashCode
public class BIAccessRestrictionInterfacePK implements Serializable {


    private int userGroupId;


    private int interfaceId;


    private int userId;

}
