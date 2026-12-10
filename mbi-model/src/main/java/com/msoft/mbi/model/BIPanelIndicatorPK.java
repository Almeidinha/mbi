package com.msoft.mbi.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@EqualsAndHashCode
public class BIPanelIndicatorPK implements Serializable {


    private int indicatorId;


    private int panelId;


    private int graphId;

}
