package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.repositories.BITenantRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.connection.ReportingConnectionPolicy;
import com.msoft.mbi.data.services.BITenantService;
import com.msoft.mbi.model.BITenantEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class BITenantServiceImpl implements BITenantService {
    private final BITenantRepository tenantRepository;
    private final AccessPolicy access;
    private final ReportingConnectionPolicy connectionPolicy;

    @Override public Set<BITenantEntity> findAll() {
        access.requireAdmin();
        return new HashSet<>(tenantRepository.findByCompanyId(access.companyId()));
    }
    @Override public BITenantEntity findById(UUID id) { return access.requireConnection(id); }
    @Override public BITenantEntity save(BITenantEntity entity) {
        access.requireAdmin();
        if (entity.getId() != null) return update(entity.getId(), entity);
        entity.setCompanyId(access.companyId());
        connectionPolicy.validate(entity);
        return tenantRepository.save(entity);
    }
    @Override public BITenantEntity update(UUID id, BITenantEntity entity) {
        access.requireAdmin();
        BITenantEntity existing = access.requireConnection(id);
        // Password is write-only in responses; an omitted value retains the secret.
        if (entity.getPassword() == null) entity.setPassword(existing.getPassword());
        entity.setId(id);
        entity.setCompanyId(existing.getCompanyId());
        connectionPolicy.validate(entity);
        return tenantRepository.save(entity);
    }
    @Override public BITenantEntity patch(UUID id, BITenantEntity patch) {
        access.requireAdmin();
        BITenantEntity entity = access.requireConnection(id);
        if (patch.getConnectionName() != null) entity.setConnectionName(patch.getConnectionName());
        if (patch.getDatabaseTypeValue() != null) entity.setDatabaseTypeValue(patch.getDatabaseTypeValue());
        if (patch.getUsername() != null) entity.setUsername(patch.getUsername());
        if (patch.getPassword() != null) entity.setPassword(patch.getPassword());
        if (patch.getUrl() != null) entity.setUrl(patch.getUrl());
        connectionPolicy.validate(entity);
        return tenantRepository.save(entity);
    }
    @Override public void delete(BITenantEntity entity) { deleteById(entity.getId()); }
    @Override public void deleteById(UUID id) {
        access.requireAdmin();
        tenantRepository.delete(access.requireConnection(id));
    }
}
