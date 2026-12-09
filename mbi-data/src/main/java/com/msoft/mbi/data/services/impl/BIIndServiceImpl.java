package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.indicators.*;
import com.msoft.mbi.data.api.mapper.indicators.BIIndInfoMapper;
import com.msoft.mbi.data.api.mapper.indicators.entities.BIIndToIndicatorDTOMapper;
import com.msoft.mbi.data.repositories.BIIndRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.BIIndService;
import com.msoft.mbi.model.BIIndEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BIIndServiceImpl implements BIIndService {
    private final BIIndRepository indRepository;
    private final BIIndInfoMapper indMapper;
    private final BIIndToIndicatorDTOMapper biIndToIndicatorDTOMapper;
    private final AccessPolicy access;

    @Override public List<BIIndEntity> findAll() { return access.visibleIndicators(); }
    @Override public BIIndEntity findById(Integer id) { return access.requireIndicator(id, false); }

    @Override public BIIndEntity save(BIIndEntity entity) {
        if (entity.getId() == null) access.requireAdmin();
        else access.requireIndicator(entity.getId(), true);
        access.requireCompany(entity.getCompanyIdByCompany().getId());
        access.requireConnection(entity.getConnectionId());
        return indRepository.save(entity);
    }

    @Override public BIIndEntity update(Integer id, BIIndEntity entity) {
        access.requireIndicator(id, true);
        entity.setId(id);
        return save(entity);
    }

    @Override public void delete(BIIndEntity entity) { deleteById(entity.getId()); }
    @Override public void deleteById(Integer id) {
        access.requireAdmin();
        indRepository.delete(access.requireIndicator(id, true));
    }

    @Override public BIIndInfoDTO getBIIndDTO(int id) { return indMapper.biEntityToDTO(findById(id)); }
    @Override public List<BIIndInfoDTO> findAllDTOs() {
        return findAll().stream().map(indMapper::biEntityToDTO).toList();
    }
    @Override public IndicatorDTO getBIIndLogicDTO(int id) { return biIndToIndicatorDTOMapper.biEntityToDTO(findById(id)); }
    @Override public List<IndicatorDTO> findAllBIIndLogicDTOs() {
        return findAll().stream().map(biIndToIndicatorDTOMapper::biEntityToDTO).toList();
    }
    @Override public void changeSequence(int id, boolean sequence) {
        access.requireIndicator(id, true);
        indRepository.changeSequence(id, sequence);
    }
    @Override public List<BIIndInfoDTO> getIndicatorListDescription() { return findAllDTOs(); }
    @Override public List<BIIndSummary> getBiSummary() {
        List<Integer> ids = findAll().stream().map(BIIndEntity::getId).toList();
        return ids.isEmpty() ? List.of() : indRepository.findByIdIn(ids, BIIndSummary.class);
    }
    @Override public List<BIIndSummary> findAllProjectedBy() { return getBiSummary(); }
}
