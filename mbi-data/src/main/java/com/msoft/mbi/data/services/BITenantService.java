package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.BITenantDTO;
import com.msoft.mbi.data.api.dtos.ConnectionListDTO;
import com.msoft.mbi.data.api.dtos.ConnectionTestResult;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.model.BITenantEntity;

import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface BITenantService {

    Set<BITenantEntity> findAll();

    PageResult<BITenantDTO> findAll(Pageable pageable);

    List<ConnectionListDTO> findAllOptions();

    BITenantEntity findById(UUID id);

    BITenantDTO save(BITenantDTO biTenant);

    BITenantDTO update(UUID id, BITenantDTO biTenant);

    BITenantDTO patch(UUID id, BITenantDTO biTenant);

    ConnectionTestResult testConnection(BITenantDTO biTenant);

    void delete(BITenantEntity biTenant);

    void deleteById(UUID id);
}
