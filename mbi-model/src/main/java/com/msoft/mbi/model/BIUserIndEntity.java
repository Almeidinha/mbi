package com.msoft.mbi.model;

import lombok.*;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "bi_user_indicator", schema = "biserver", catalog = "biserver")
@IdClass(BIUserIndPK.class)
public class BIUserIndEntity {

    @Id @Basic
    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Id @Basic
    @Column(name = "indicator_id", nullable = false)
    private Integer indicatorId;

    @Basic
    @Column(name = "can_change", nullable = false)
    private boolean canChange;

    @Basic
    @Column(name = "is_favorite", nullable = false)
    private boolean favorite;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "indicator_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIIndEntity biIndByInd;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof BIUserIndEntity entity)) return false;
        return getUserId() != null && getIndicatorId() != null
                && java.util.Objects.equals(getUserId(), entity.getUserId())
                && java.util.Objects.equals(getIndicatorId(), entity.getIndicatorId());
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(getUserId(), getIndicatorId());
    }
}
