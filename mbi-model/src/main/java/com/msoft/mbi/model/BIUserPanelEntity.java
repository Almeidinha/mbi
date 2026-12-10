package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;
import java.sql.Date;
import java.sql.Time;

@Getter
@Setter
@Entity
@Table(name = "bi_user_panel", schema = "biserver", catalog = "biserver")
@IdClass(BIUserPanelPK.class)
public class BIUserPanelEntity {

    @Id
    @Column(name = "panel_id", nullable = false)
    private int panelId;

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Column(name = "last_access_date", nullable = false)
    private Date lastAccessDate;

    @Column(name = "last_access_hour", nullable = false, length = 8)
    private Time lastAccessHour;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIPanelEntity biPanelByPanel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

}
