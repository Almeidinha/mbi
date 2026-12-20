package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIUserGroupPanelEntity;
import com.msoft.mbi.model.BIUserGroupPanelPK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BIUserGroupPanelRepository extends JpaRepository<BIUserGroupPanelEntity, BIUserGroupPanelPK> {

    List<BIUserGroupPanelEntity> findByPanelId(int panelId);

    List<BIUserGroupPanelEntity> findByUserGroupId(int userGroupId);

    Optional<BIUserGroupPanelEntity> findByPanelIdAndUserGroupId(int panelId, int userGroupId);
}
