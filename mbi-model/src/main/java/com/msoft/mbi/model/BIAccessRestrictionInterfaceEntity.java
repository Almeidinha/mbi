package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_access_restriction_interface", schema = "biserver", catalog = "biserver")
@IdClass(BIAccessRestrictionInterfacePK.class)
public class BIAccessRestrictionInterfaceEntity {

    @Id
    @Column(name = "user_group_id", nullable = false)
    private int userGroupId;

    @Id
    @Column(name = "interface_id", nullable = false)
    private int interfaceId;

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_group_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserGroupEntity biUserGroupByUserGroup;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interface_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIInterfaceEntity biInterfaceByInterface;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

}
