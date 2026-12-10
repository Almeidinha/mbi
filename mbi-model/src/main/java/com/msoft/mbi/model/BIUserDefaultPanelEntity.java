package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_default_panel", schema = "biserver", catalog = "biserver")
@IdClass(BIUserDefaultPanelPK.class)
public class BIUserDefaultPanelEntity {

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Id
    @Column(name = "panel_id", nullable = false)
    private int panelId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIPanelEntity biPanelByPanel;
}
