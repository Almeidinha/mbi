package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_graph_par", schema = "biserver", catalog = "biserver")
@IdClass(BIGraphParPK.class)
public class BIGraphParEntity {

    @Id
    @Column(name = "indicator_id", nullable = false)
    private int indicatorId;

    @Id
    @Column(name = "graph_id", nullable = false)
    private int graphId;

    @Id
    @Column(name = "graph_type", nullable = false)
    private int graphType;

    @Id
    @Column(name = "parameter_description", nullable = false, length = 40)
    private String parameterDescription;

    @Basic
    @Column(name = "parameter_value", length = 100)
    private String parameterValue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "indicator_id", referencedColumnName = "indicator_id", nullable = false, insertable = false, updatable = false),
            @JoinColumn(name = "graph_id", referencedColumnName = "graph_id", nullable = false, insertable = false, updatable = false)
    })
    private BIAnalysisGraphEntity biAnalysisGraph;

}
