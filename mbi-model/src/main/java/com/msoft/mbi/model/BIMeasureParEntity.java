package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_measure_par", schema = "biserver", catalog = "biserver")
@IdClass(BIMeasureParPK.class)
public class BIMeasureParEntity {

    @Id
    @Column(name = "indicator_id", nullable = false)
    private int indicatorId;

    @Id
    @Column(name = "graph_id", nullable = false)
    private int graphId;

    @Id
    @Column(name = "field_id", nullable = false)
    private int fieldId;

    @Id
    @Column(name = "sequence_value", nullable = false)
    private int sequenceValue;

    @Basic
    @Column(name = "value", nullable = false, length = 100)
    private String value;

    @Basic
    @Column(name = "color", length = 7)
    private String color;

    @Basic
    @Column(name = "font", length = 30)
    private String font;

    @Basic
    @Column(name = "font_size")
    private Integer fontSize;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "indicator_id", referencedColumnName = "indicator_id", nullable = false, insertable = false, updatable = false),
            @JoinColumn(name = "graph_id", referencedColumnName = "graph_id", nullable = false, insertable = false, updatable = false)
    })
    private BIAnalysisGraphEntity biAnalysisGraph;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "indicator_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIIndEntity biIndByInd;

}
