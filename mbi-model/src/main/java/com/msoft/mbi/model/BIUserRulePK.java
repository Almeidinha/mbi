package com.msoft.mbi.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@EqualsAndHashCode
public class BIUserRulePK implements Serializable {


    private int userId;


    private int ruleTypeId;


    private int ruleTypeActionId;


    private int rule;

}
