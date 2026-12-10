package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;
import java.sql.Date;

@Getter
@Setter
@Entity
@Table(name = "bi_analysis_user_access", schema = "biserver", catalog = "biserver")
@IdClass(BIAnalysisUserPK.class)
public class BIAnalysisUserAccessEntity {

    @Id
    @Column(name = "indicator_id", nullable = false)
    private int indicatorId;

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Id
    @Column(name = "last_access_date", nullable = false)
    private Date lastAccessDate;

    @Id
    @Column(name = "last_access_hour", nullable = false, length = 8)
    private String lastAccessHour;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "indicator_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIIndEntity biIndByInd;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

}
