package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.user.BIUserGroupDTO;
import com.msoft.mbi.data.api.mapper.user.BIUserGroupMapper;
import com.msoft.mbi.data.repositories.BIUserGroupRepository;
import com.msoft.mbi.data.services.BICompanyService;
import com.msoft.mbi.data.services.BIUserGroupService;
import com.msoft.mbi.model.BICompanyEntity;
import com.msoft.mbi.model.BIUserGroupEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@org.springframework.transaction.annotation.Transactional
@RequiredArgsConstructor
public class BIUserGroupServiceImpl implements BIUserGroupService {

    private final BIUserGroupRepository userGroupRepository;
    private final BIUserGroupMapper userGroupMapper;
    private final BICompanyService companyService;
    private final com.msoft.mbi.data.security.AccessPolicy access;

    @Override
    public List<BIUserGroupDTO> findAll() {
        return userGroupRepository.findByBiCompanies_Id(access.companyId()).stream()
                .map(userGroupMapper::biUserGroupEntityToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<BIUserGroupDTO> findByBiCompanies() {

        final int companyId = this.companyService.getCurrentUserCompanyId();

        return userGroupRepository.findByBiCompanies_Id(companyId).stream()
                .map(userGroupMapper::biUserGroupEntityToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public PageResult<BIUserGroupDTO> findByBiCompanies(Pageable pageable) {
        final int companyId = this.companyService.getCurrentUserCompanyId();
        return PageResult.from(
                userGroupRepository.findDistinctByBiCompanies_Id(companyId, pageable)
                        .map(userGroupMapper::biUserGroupEntityToDTO));
    }

    @Override
    public BIUserGroupDTO findById(Integer id) {
        return this.userGroupMapper
                .biUserGroupEntityToDTO(access.requireGroup(id));

    }

    @Override
    public BIUserGroupDTO save(BIUserGroupDTO biUserGroupDTO) {

        access.requireAdmin();
        if (biUserGroupDTO.getId() != null) throw new IllegalArgumentException("New groups must not specify an id");
        if (biUserGroupDTO.getVersion() != null) throw new IllegalArgumentException("New resources must not specify a version");
        int companyId = access.companyId();

        BIUserGroupEntity biUserGroup = BIUserGroupEntity.builder().name(biUserGroupDTO.getName())
                .description(biUserGroupDTO.getDescription()).roleCode(biUserGroupDTO.getRoleCode()).build();
        biUserGroup.addCompany(BICompanyEntity.builder().id(companyId).build());

        final BIUserGroupEntity newBiUserGroup = this.userGroupRepository.saveAndFlush(biUserGroup);
        return this.userGroupMapper.biUserGroupEntityToDTO(newBiUserGroup);
    }

    @Override
    public BIUserGroupDTO update(Integer id, BIUserGroupDTO userGroupDTO) {
        BIUserGroupEntity biUserGroup = access.requireEditableGroup(id);
        com.msoft.mbi.data.security.Versions.requireCurrent(userGroupDTO.getVersion(), biUserGroup.getVersion());
        biUserGroup.setName(userGroupDTO.getName());
        biUserGroup.setDescription(userGroupDTO.getDescription());
        biUserGroup.setRoleCode(userGroupDTO.getRoleCode());
        biUserGroup.setId(id);

        this.userGroupRepository.saveAndFlush(biUserGroup);

        return userGroupMapper.biUserGroupEntityToDTO(biUserGroup);
    }

    @Override
    public void delete(BIUserGroupDTO biUserGroupDTO) {
        deleteById(biUserGroupDTO.getId());
    }

    @Override
    public void deleteById(Integer id) {
        this.userGroupRepository.delete(access.requireEditableGroup(id));
    }
}
