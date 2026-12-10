package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_group_default_panel", schema = "biserver", catalog = "biserver")
@IdClass(BIUserGroupDefaultPanelPK.class)
public class BIUserGroupDefaultPanelEntity {

    @Id
    @Column(name = "user_group_id", nullable = false)
    private int userGroupId;

    @Id
    @Column(name = "panel_id", nullable = false)
    private int panelId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_group_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserGroupEntity biUserGroupByUserGroup;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIPanelEntity biPanelByPanel;

}
