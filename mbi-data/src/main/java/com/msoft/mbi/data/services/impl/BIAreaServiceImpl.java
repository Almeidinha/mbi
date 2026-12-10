package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.BIAreaDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.repositories.BIAreaRepository;
import com.msoft.mbi.data.services.BIAreaService;
import com.msoft.mbi.model.BIAreaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@org.springframework.transaction.annotation.Transactional
@RequiredArgsConstructor
public class BIAreaServiceImpl implements BIAreaService {

    private final BIAreaRepository areaRepository;
    private final com.msoft.mbi.data.security.AccessPolicy access;

    @Override
    public List<BIAreaEntity> findAll() {
        return this.areaRepository.findByCompanyIdOrderByDescriptionDesc(access.companyId());
    }

    @Override
    public PageResult<BIAreaDTO> findAll(Pageable pageable) {
        return PageResult.from(
                this.areaRepository.findByCompanyId(access.companyId(), pageable)
                        .map(area -> new BIAreaDTO(area.getId(),
                                area.getVersion() == null ? null : area.getVersion().intValue(),
                                area.getCompanyId(),
                                area.getDescription())));
    }

    @Override
    public BIAreaEntity findById(Integer id) {
        BIAreaEntity area = this.areaRepository.findById(id).orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Access denied"));
        access.requireCompany(area.getCompanyId());
        return area;
    }

    @Override
    public BIAreaEntity save(BIAreaEntity biArea) {
        access.requireAdmin();
        if (biArea.getId() != null) {
            BIAreaEntity current = findById(biArea.getId());
            com.msoft.mbi.data.security.Versions.requireCurrent(biArea.getVersion(), current.getVersion());
            biArea.setVersion(current.getVersion());
        }
        if (biArea.getId() == null && biArea.getVersion() != null) throw new IllegalArgumentException("New resources must not specify a version");
        biArea.setCompanyId(access.companyId());
        return this.areaRepository.saveAndFlush(biArea);
    }

    @Override
    public BIAreaEntity update(Integer id, BIAreaEntity biArea) {
        biArea.setId(id);
        access.requireAdmin();
        if (biArea.getId() != null) {
            BIAreaEntity current = findById(biArea.getId());
            com.msoft.mbi.data.security.Versions.requireCurrent(biArea.getVersion(), current.getVersion());
            biArea.setVersion(current.getVersion());
        }
        biArea.setCompanyId(access.companyId());
        return this.areaRepository.saveAndFlush(biArea);
    }

    @Override
    public void delete(BIAreaEntity biArea) {
        deleteById(biArea.getId());
    }

    @Override
    public void deleteById(Integer id) {
        access.requireAdmin();
        this.areaRepository.delete(findById(id));
    }

}
