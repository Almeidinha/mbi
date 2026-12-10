package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_slideshow_default", schema = "biserver", catalog = "biserver")
@IdClass(BIUserSlideshowDefaultPK.class)
public class BIUserSlideshowDefaultEntity {

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Id
    @Column(name = "slideshow_id", nullable = false)
    private int slideshowId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "slideshow_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BISlideshowEntity biSlideshowBySlideshow;

}
