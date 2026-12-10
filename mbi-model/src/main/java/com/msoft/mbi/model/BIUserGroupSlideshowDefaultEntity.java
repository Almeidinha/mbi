package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_group_slideshow_default", schema = "biserver", catalog = "biserver")
@IdClass(BIUserGroupSlideshowDefaultPK.class)
public class BIUserGroupSlideshowDefaultEntity {

    @Id
    @Column(name = "user_group_id", nullable = false)
    private int userGroupId;

    @Id
    @Column(name = "slideshow_id", nullable = false)
    private int slideshowId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_group_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserGroupEntity biUserGroupByUserGroup;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "slideshow_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BISlideshowEntity biSlideshowBySlideshow;

}
