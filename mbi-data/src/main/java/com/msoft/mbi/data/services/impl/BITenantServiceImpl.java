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
    private final com.msoft.mbi.data.repositories.BIIndRepository indicators;
    private final ReportingConnectionPolicy connectionPolicy;

    @Override public Set<BITenantEntity> findAll() {
        access.requireAdmin();
        return new HashSet<>(tenantRepository.findByCompanyId(access.companyId()));
    }
    @Override public BITenantEntity findById(UUID id) { return access.requireConnection(id); }
    @Override public BITenantEntity save(BITenantEntity entity) {
        access.requireAdmin();
        if (entity.getId() != null) return update(entity.getId(), entity);
        if (entity.getVersion() != null) throw new IllegalArgumentException("New resources must not specify a version");
        entity.setCompanyId(access.companyId());
        connectionPolicy.validate(entity);
        return tenantRepository.saveAndFlush(entity);
    }
    @Override public BITenantEntity update(UUID id, BITenantEntity entity) {
        access.requireAdmin();
        BITenantEntity existing = access.requireConnection(id);
        com.msoft.mbi.data.security.Versions.requireCurrent(entity.getVersion(), existing.getVersion());
        entity.setVersion(existing.getVersion());
        // Password is write-only in responses; an omitted value retains the secret.
        if (entity.getPassword() == null) entity.setPassword(existing.getPassword());
        entity.setId(id);
        entity.setCompanyId(existing.getCompanyId());
        connectionPolicy.validate(entity);
        return tenantRepository.saveAndFlush(entity);
    }
    @Override public BITenantEntity patch(UUID id, BITenantEntity patch) {
        access.requireAdmin();
        BITenantEntity entity = access.requireConnection(id);
        com.msoft.mbi.data.security.Versions.requireCurrent(patch.getVersion(), entity.getVersion());
        if (patch.getConnectionName() != null) entity.setConnectionName(patch.getConnectionName());
        if (patch.getDatabaseTypeValue() != null) entity.setDatabaseTypeValue(patch.getDatabaseTypeValue());
        if (patch.getUsername() != null) entity.setUsername(patch.getUsername());
        if (patch.getPassword() != null) entity.setPassword(patch.getPassword());
        if (patch.getUrl() != null) entity.setUrl(patch.getUrl());
        connectionPolicy.validate(entity);
        return tenantRepository.saveAndFlush(entity);
    }
    @Override public void delete(BITenantEntity entity) { deleteById(entity.getId()); }
    @Override public void deleteById(UUID id) {
        access.requireAdmin();
        BITenantEntity connection = access.requireConnection(id);
        if (indicators.existsByConnectionId(id)) throw new com.msoft.mbi.data.services.ConnectionInUseException();
        try {
            tenantRepository.delete(connection);
            tenantRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException exception) {
            // The database foreign key also covers a reference created after the precheck.
            throw new com.msoft.mbi.data.services.ConnectionInUseException();
        }
    }
}
