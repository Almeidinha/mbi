package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_group_panel", schema = "biserver", catalog = "biserver")
@IdClass(BIUserGroupPanelPK.class)
public class BIUserGroupPanelEntity {

    @Id
    @Column(name = "panel_id", nullable = false)
    private int panelId;

    @Id
    @Column(name = "user_group_id", nullable = false)
    private int userGroupId;

    @Basic
    @Column(name = "can_edit", nullable = false, length = 1)
    private boolean canEdit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIPanelEntity biPanelByPanel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_group_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserGroupEntity biUserGroupByUserGroup;

}
