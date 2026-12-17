package com.msoft.mbi.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "bi_home_layout", schema = "biserver", catalog = "biserver")
public class BIHomeLayoutEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Integer companyId;

    @Lob
    @Column(name = "layout_json", nullable = false, columnDefinition = "LONGTEXT")
    private String layoutJson;

    @Column(name = "row_version", nullable = false)
    private Long rowVersion = 0L;
}
