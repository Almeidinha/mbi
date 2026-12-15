package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.indicators.*;
import com.msoft.mbi.data.api.mapper.indicators.BIIndInfoMapper;
import com.msoft.mbi.data.api.mapper.indicators.entities.BIIndToIndicatorDTOMapper;
import com.msoft.mbi.data.repositories.BIIndRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.BIIndService;
import com.msoft.mbi.model.BIIndEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@org.springframework.transaction.annotation.Transactional(readOnly = true)
@RequiredArgsConstructor
public class BIIndServiceImpl implements BIIndService {
    private final BIIndRepository indRepository;
    private final BIIndInfoMapper indMapper;
    private final BIIndToIndicatorDTOMapper biIndToIndicatorDTOMapper;
    private final AccessPolicy access;
    private final com.msoft.mbi.data.services.BIUserIndService userIndService;
    private final com.msoft.mbi.data.services.BIUserGroupIndService userGroupIndService;
    private final com.msoft.mbi.data.services.BIDimMetricRestrictionService restrictionService;

    @Override public List<BIIndEntity> findAll() { return access.visibleIndicators(); }
    @Override public BIIndEntity findById(Integer id) { return access.requireIndicator(id, false); }

    @Override @org.springframework.transaction.annotation.Transactional
    public BIIndEntity save(BIIndEntity entity) {
        if (entity.getId() == null) access.requireAdmin();
        else access.requireIndicator(entity.getId(), true);
        access.requireCompany(entity.getCompanyIdByCompany().getId());
        access.requireConnection(entity.getConnectionId());
        return indRepository.saveAndFlush(entity);
    }

    @Override @org.springframework.transaction.annotation.Transactional
    public BIIndEntity update(Integer id, BIIndEntity entity) {
        access.requireIndicator(id, true);
        entity.setId(id);
        return save(entity);
    }

    @Override @org.springframework.transaction.annotation.Transactional
    public void delete(BIIndEntity entity) { deleteById(entity.getId()); }
    @Override @org.springframework.transaction.annotation.Transactional
    public void deleteById(Integer id) {
        access.requireAdmin();
        BIIndEntity entity = access.requireIndicator(id, true);
        // Remove dependent grants/restrictions first; the remaining child tables are
        // enforced by database foreign keys and reported as a conflict below.
        userIndService.deleteByIndicatorId(id);
        userGroupIndService.deleteByIndicatorId(id);
        restrictionService.deleteByIndicator(id);
        try {
            indRepository.delete(entity);
            indRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException exception) {
            throw new com.msoft.mbi.data.services.AnalysisInUseException();
        }
    }

    @Override public BIIndInfoDTO getBIIndDTO(int id) { return indMapper.biEntityToDTO(findById(id)); }
    @Override public List<BIIndInfoDTO> findAllDTOs() {
        return findAll().stream().map(indMapper::biEntityToDTO).toList();
    }

    @Override public PageResult<BIIndInfoDTO> findAllDTOs(Pageable pageable) {
        return PageResult.from(
                indRepository.findVisible(
                        access.companyId(),
                        access.currentUser().getId(),
                        access.currentUser().getBiUserGroupByUserGroup().getId(),
                        access.isAdmin(),
                        pageable
                ).map(indMapper::biEntityToDTO)
        );
    }
    @Override public IndicatorDTO getBIIndLogicDTO(int id) { return biIndToIndicatorDTOMapper.biEntityToDTO(findById(id)); }
    @Override public List<IndicatorDTO> findAllBIIndLogicDTOs() {
        return findAll().stream().map(biIndToIndicatorDTOMapper::biEntityToDTO).toList();
    }
    @Override @org.springframework.transaction.annotation.Transactional
    public void changeSequence(int id, boolean sequence) {
        BIIndEntity indicator = access.requireIndicator(id, true);
        indicator.setUsesSequence(sequence);
        // Bump the edit sequence so the cached analysis table is invalidated.
        indicator.setEditSequence(Math.incrementExact(indicator.getEditSequence()));
        indRepository.saveAndFlush(indicator);
    }
    @Override public List<BIIndInfoDTO> getIndicatorListDescription() { return findAllDTOs(); }
    @Override public List<BIIndSummary> getBiSummary() {
        return findAll().stream().map(IndicatorSummarySnapshot::from).toList();
    }
    @Override public List<BIIndSummary> findAllProjectedBy() { return getBiSummary(); }
}
