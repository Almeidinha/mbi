package com.msoft.mbi.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.sql.Date;

@Getter
@Setter
@EqualsAndHashCode
public class BIAnalysisUserPK implements Serializable {


    private int indicatorId;


    private int userId;


    private Date lastAccessDate;


    private String lastAccessHour;

}
