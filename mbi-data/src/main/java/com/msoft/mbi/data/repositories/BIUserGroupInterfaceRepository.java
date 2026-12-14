package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIUserGroupInterfaceEntity;
import com.msoft.mbi.model.BIUserGroupInterfacePK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BIUserGroupInterfaceRepository extends JpaRepository<BIUserGroupInterfaceEntity, BIUserGroupInterfacePK> {
}
