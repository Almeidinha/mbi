package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_panel_intercalation", schema = "biserver", catalog = "biserver")
@IdClass(BIPanelIntercalationPK.class)
public class BIPanelIntercalationEntity {

    @Id
    @Column(name = "intercalation_id", nullable = false)
    private int intercalationId;

    @Id
    @Column(name = "panel_id", nullable = false)
    private int panelId;

    @Basic
    @Column(name = "sequence", nullable = false)
    private int sequence;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "intercalation_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIIntercalationEntity biIntercalationByIntercalation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "painel_id", referencedColumnName = "id", nullable = false)
    private BIPanelEntity biPanelByPanel;
}
