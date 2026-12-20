package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIUserPanelEntity;
import com.msoft.mbi.model.BIUserPanelPK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BIUserPanelRepository extends JpaRepository<BIUserPanelEntity, BIUserPanelPK> {

    List<BIUserPanelEntity> findByPanelId(int panelId);

    List<BIUserPanelEntity> findByUserId(int userId);

    boolean existsByPanelIdAndUserId(int panelId, int userId);
}
