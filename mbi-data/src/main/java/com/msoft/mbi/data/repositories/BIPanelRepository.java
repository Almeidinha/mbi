package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIPanelEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BIPanelRepository extends JpaRepository<BIPanelEntity, Integer> {
}
