package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_interface", schema = "biserver", catalog = "biserver")
@IdClass(BIUserInterfacePK.class)
public class BIUserInterfaceEntity {

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Id
    @Column(name = "interface_id", nullable = false)
    private int interfaceId;

    @Basic
    @Column(name = "permission_level", nullable = false)
    private int permissionLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interface_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIInterfaceEntity biInterfaceByInterface;

}
