package com.msoft.mbi.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import lombok.*;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "bi_user_group_indicator", schema = "biserver", catalog = "biserver")
@IdClass(BIUserGroupIndicatorPK.class)
public class BIUserGroupIndEntity {

    @Id @Basic
    @Column(name = "indicator_id", nullable = false)
    private Integer indicatorId;

    @Id @Basic
    @Column(name = "user_group_id", nullable = false)
    private Integer userGroupId;

    @Basic
    @Column(name = "can_edit", nullable = false)
    private boolean canEdit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "indicator_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIIndEntity biIndByInd;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_group_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserGroupEntity biUserGroupByUserGroup;

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof BIUserGroupIndEntity entity)) return false;
        return getUserGroupId() != null && getIndicatorId() != null
                && java.util.Objects.equals(getUserGroupId(), entity.getUserGroupId())
                && java.util.Objects.equals(getIndicatorId(), entity.getIndicatorId());
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(getUserGroupId(), getIndicatorId());
    }
}
