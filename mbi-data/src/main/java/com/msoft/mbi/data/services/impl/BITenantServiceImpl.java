package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.BITenantDTO;
import com.msoft.mbi.data.api.dtos.ConnectionListDTO;
import com.msoft.mbi.data.api.dtos.ConnectionTestResult;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.mapper.BITenantMapper;
import com.msoft.mbi.data.repositories.BITenantRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.connection.ReportingConnectionPolicy;
import com.msoft.mbi.data.services.BITenantService;
import com.msoft.mbi.model.BITenantEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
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
    private final BITenantMapper tenantMapper;

    @Override public Set<BITenantEntity> findAll() {
        access.requireAdmin();
        return new HashSet<>(tenantRepository.findByCompanyId(access.companyId()));
    }

    @Override public PageResult<BITenantDTO> findAll(Pageable pageable) {
        access.requireAdmin();
        return PageResult.from(tenantRepository.findByCompanyId(access.companyId(), pageable)
                .map(tenantMapper::biEntityToDTO));
    }

    @Override public java.util.List<ConnectionListDTO> findAllOptions() {
        access.requireAdmin();
        return tenantMapper.entityListToListDTOs(tenantRepository.findByCompanyId(access.companyId()));
    }

    @Override public BITenantEntity findById(UUID id) { return access.requireConnection(id); }

    @Override public BITenantDTO save(BITenantDTO dto) {
        access.requireAdmin();
        if (dto.getId() != null) {
            return update(dto.getId(), dto);
        }
        if (dto.getVersion() != null) throw new IllegalArgumentException("New resources must not specify a version");
        BITenantEntity entity = tenantMapper.dtoToEntity(dto);
        entity.setCompanyId(access.companyId());
        connectionPolicy.validate(entity);
        return tenantMapper.biEntityToDTO(tenantRepository.saveAndFlush(entity));
    }

    @Override public BITenantDTO update(UUID id, BITenantDTO dto) {
        access.requireAdmin();
        BITenantEntity existing = access.requireConnection(id);
        com.msoft.mbi.data.security.Versions.requireCurrent(
                dto.getVersion() == null ? null : dto.getVersion().longValue(),
                existing.getVersion());
        // Nulls are ignored, including the write-only password: an omitted value retains the secret.
        tenantMapper.updateEntityFromDto(dto, existing);
        existing.setId(id);
        connectionPolicy.validate(existing);
        return tenantMapper.biEntityToDTO(tenantRepository.saveAndFlush(existing));
    }

    @Override public BITenantDTO patch(UUID id, BITenantDTO patchDto) {
        access.requireAdmin();
        BITenantEntity entity = access.requireConnection(id);
        com.msoft.mbi.data.security.Versions.requireCurrent(
                patchDto.getVersion() == null ? null : patchDto.getVersion().longValue(),
                entity.getVersion());
        if (patchDto.getConnectionName() != null) entity.setConnectionName(patchDto.getConnectionName());
        if (patchDto.getDatabaseTypeValue() != null) entity.setDatabaseTypeValue(patchDto.getDatabaseTypeValue());
        if (patchDto.getUsername() != null) entity.setUsername(patchDto.getUsername());
        if (patchDto.getPassword() != null) entity.setPassword(patchDto.getPassword());
        if (patchDto.getUrl() != null) entity.setUrl(patchDto.getUrl());
        connectionPolicy.validate(entity);
        return tenantMapper.biEntityToDTO(tenantRepository.saveAndFlush(entity));
    }

    @Override
    public ConnectionTestResult testConnection(BITenantDTO dto) {
        access.requireAdmin();
        // Reuse the connection policy (URL prefix + host allowlist + options) so
        // this endpoint can't be used to reach arbitrary hosts.
        BITenantEntity entity = tenantMapper.dtoToEntity(dto);
        try {
            connectionPolicy.validate(entity);
        } catch (IllegalArgumentException exception) {
            return new ConnectionTestResult(false, exception.getMessage());
        }
        try (java.sql.Connection connection =
                     java.sql.DriverManager.getConnection(dto.getUrl(), dto.getUsername(), dto.getPassword())) {
            return new ConnectionTestResult(true, "Connection successful");
        } catch (Exception exception) {
            return new ConnectionTestResult(false, exception.getMessage());
        }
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
