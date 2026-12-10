package com.msoft.mbi.data.api.dtos.indicators;

import com.msoft.mbi.model.BIIndEntity;
import java.util.List;

/** Fully materialized projection: JSON serialization never triggers a database query. */
public record IndicatorSummarySnapshot(Integer id, String name, Integer areaId, String areaName,
                                       List<BIIndSummary.UserIndicators> biUserIndicators,
                                       List<BIIndSummary.UserGroupIndicators> biUserGroupIndicators) implements BIIndSummary {
    public static BIIndSummary from(BIIndEntity indicator) {
        return new IndicatorSummarySnapshot(indicator.getId(), indicator.getName(), indicator.getBiAreaByArea().getId(),
                indicator.getBiAreaByArea().getDescription(),
                indicator.getBiUserIndicators().stream().map(grant -> (UserIndicators) new UserGrant(grant.getUserId(), grant.isFavorite(), grant.isCanChange())).toList(),
                indicator.getBiUserGroupIndicators().stream().map(grant -> (UserGroupIndicators) new GroupGrant(grant.getUserGroupId(), grant.isCanEdit())).toList());
    }
    @Override public Integer getId() { return id; }
    @Override public String getName() { return name; }
    @Override public Integer getAreaId() { return areaId; }
    @Override public String getAreaName() { return areaName; }
    @Override public List<UserIndicators> getBiUserIndicators() { return biUserIndicators; }
    @Override public List<UserGroupIndicators> getBiUserGroupIndicators() { return biUserGroupIndicators; }
    public record UserGrant(Integer userId, boolean favorite, boolean canChange) implements UserIndicators {
        @Override public Integer getUserId() { return userId; }
        @Override public boolean isFavorite() { return favorite; }
        @Override public boolean isCanChange() { return canChange; }
    }
    public record GroupGrant(Integer userGroupId, boolean canEdit) implements UserGroupIndicators {
        @Override public Integer getUserGroupId() { return userGroupId; }
        @Override public boolean isCanEdit() { return canEdit; }
    }
}
