package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_panel_user", schema = "biserver", catalog = "biserver")
@IdClass(BIPanelUserPK.class)
public class BIPanelUserEntity {

    @Id
    @Column(name = "panel_id", nullable = false)
    private int panelId;

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Basic
    @Column(name = "allow_change", nullable = false)
    private boolean allowChange;

    @Basic
    @Column(name = "is_favorite")
    private boolean favorite;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIPanelEntity biPanelByPanel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

}
