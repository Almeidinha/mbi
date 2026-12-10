package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_restriction", schema = "biserver", catalog = "biserver")
@IdClass(BIUserRestrictionPK.class)
public class BIUserRestrictionEntity {

    @Id
    @Column(name = "indicator_id", nullable = false)
    private int indicatorId;

    @Id
    @Column(name = "restriction_id", nullable = false)
    private int restrictionId;

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Id
    @Column(name = "write_permission", nullable = false, length = 1)
    private boolean writePermission;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "indicator_id", referencedColumnName = "indicator_id", nullable = false, insertable = false, updatable = false),
            @JoinColumn(name = "restriction_id", referencedColumnName = "restriction_id", nullable = false, insertable = false, updatable = false)
    })
    private BIRestrictionEntity biRestriction;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "indicator_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIIndEntity biIndByInd;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

}
