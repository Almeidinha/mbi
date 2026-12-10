package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIUserGroupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BIUserGroupRepository extends JpaRepository<BIUserGroupEntity, Integer> {


    //@Query("SELECT bug FROM BIUserGroupEntity bug JOIN bug.biCompanies c WHERE c.id = :companiId")
    List<BIUserGroupEntity> findByBiCompanies_Id(int companyId);

    org.springframework.data.domain.Page<BIUserGroupEntity> findDistinctByBiCompanies_Id(int companyId, org.springframework.data.domain.Pageable pageable);
}
