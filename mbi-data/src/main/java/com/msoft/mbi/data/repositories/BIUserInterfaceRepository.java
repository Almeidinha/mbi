package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIUserInterfaceEntity;
import com.msoft.mbi.model.BIUserInterfacePK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BIUserInterfaceRepository extends JpaRepository<BIUserInterfaceEntity, BIUserInterfacePK> {
}
