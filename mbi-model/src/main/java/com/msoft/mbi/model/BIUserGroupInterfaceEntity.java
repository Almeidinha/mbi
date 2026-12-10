package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_group_interface", schema = "biserver", catalog = "biserver")
@IdClass(BIUserGroupInterfacePK.class)
public class BIUserGroupInterfaceEntity {

    @Id
    @Column(name = "user_group_id", nullable = false)
    private int userGroupId;

    @Id
    @Column(name = "interface_id", nullable = false)
    private int interfaceId;

    @Basic
    @Column(name = "permission_level", nullable = false)
    private int permissionLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_group_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserGroupEntity biUserGroupByUserGroup;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interface_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIInterfaceEntity biInterfaceByInterface;

}
