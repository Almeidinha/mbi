package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIPanelIndicatorEntity;
import com.msoft.mbi.model.BIPanelIndicatorPK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BIPanelIndicatorRepository extends JpaRepository<BIPanelIndicatorEntity, BIPanelIndicatorPK> {

    List<BIPanelIndicatorEntity> findByPanelIdOrderByTopCoordsAscLeftCoordsAsc(int panelId);
}
