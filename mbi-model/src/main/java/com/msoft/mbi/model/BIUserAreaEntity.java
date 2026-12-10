package com.msoft.mbi.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Objects;

@Getter
@Setter
@Entity
@Table(name = "bi_user_area", schema = "biserver", catalog = "biserver")
@IdClass(BIUserAreaPK.class)
public class BIUserAreaEntity {

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Id
    @Column(name = "area_id", nullable = false)
    private int areaId;

}
