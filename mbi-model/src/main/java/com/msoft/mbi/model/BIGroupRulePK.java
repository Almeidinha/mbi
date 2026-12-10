package com.msoft.mbi.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@EqualsAndHashCode
public class BIGroupRulePK implements Serializable {


    private int userGroupId;


    private int ruleType;


    private int ruleTypeActionId;


    private int rule;

}
