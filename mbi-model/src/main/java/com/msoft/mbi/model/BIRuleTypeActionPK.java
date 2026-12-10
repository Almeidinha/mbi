package com.msoft.mbi.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@EqualsAndHashCode
public class BIRuleTypeActionPK implements Serializable {


    private int ruleTypeId;


    private int ruleTypeActionId;

}
