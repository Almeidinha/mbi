package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_group_rule", schema = "biserver", catalog = "biserver")
@IdClass(BIGroupRulePK.class)
public class BIGroupRuleEntity {

    @Id
    @Column(name = "user_group_id", nullable = false)
    private int userGroupId;

    @Id
    @Column(name = "rule_type_id", nullable = false)
    private int ruleType;

    @Id
    @Column(name = "rule_type_action_id", nullable = false)
    private int ruleTypeActionId;

    @Basic
    @Column(name = "product_id", nullable = false)
    private int productId;

    @Id
    @Column(name = "rule", nullable = false)
    private int rule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_group_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserGroupEntity biUserGroupByUserGroup;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "rule_type_id", referencedColumnName = "rule_type_id", nullable = false, insertable = false, updatable = false),
            @JoinColumn(name = "rule_type_action_id", referencedColumnName = "rule_type_action_id", nullable = false, insertable = false, updatable = false)
    })
    private BIRuleTypeActionEntity biRuleTypeByRuleType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIProductEntity biProductByProduct;

}
