package com.msoft.mbi.model;

import jakarta.persistence.Basic;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@EqualsAndHashCode
public class BIUserGroupDocumentsPK implements Serializable {

    @Basic

    private int documentId;

    @Basic

    private int userGroupId;

}
