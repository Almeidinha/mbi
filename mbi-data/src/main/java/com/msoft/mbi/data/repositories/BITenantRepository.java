package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BITenantEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface BITenantRepository extends JpaRepository<BITenantEntity, UUID> {
    java.util.List<BITenantEntity> findByCompanyId(Integer companyId);
    org.springframework.data.domain.Page<BITenantEntity> findByCompanyId(Integer companyId, org.springframework.data.domain.Pageable pageable);
}
