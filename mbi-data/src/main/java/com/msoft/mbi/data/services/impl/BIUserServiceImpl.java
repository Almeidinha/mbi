package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.user.BIUserDTO;
import com.msoft.mbi.data.api.dtos.user.UserListDTO;
import com.msoft.mbi.data.api.mapper.user.BIUserMapper;
import com.msoft.mbi.data.repositories.BIUserRepository;
import com.msoft.mbi.data.services.AuthenticationFacade;
import com.msoft.mbi.data.services.BICompanyService;
import com.msoft.mbi.data.services.BIUserService;
import com.msoft.mbi.model.BICompanyEntity;
import com.msoft.mbi.model.BIUserEntity;
import com.msoft.mbi.model.BIUserGroupEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@org.springframework.transaction.annotation.Transactional
@RequiredArgsConstructor
public class BIUserServiceImpl implements BIUserService {

    private final BIUserRepository userRepository;
    private final BIUserMapper userMapper;
    private final BICompanyService companyService;
    private final AuthenticationFacade authenticationFacade;
    private final com.msoft.mbi.data.security.AccessPolicy access;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;


    @Override
    public List<BIUserDTO> findAll() {
        return this.userRepository.findByBiCompany_Id(access.companyId())
                .stream()
                .map(userMapper::biUserEntityToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public PageResult<BIUserDTO> findAll(Pageable pageable) {
        return PageResult.from(
                this.userRepository.findByBiCompany_Id(access.companyId(), pageable)
                        .map(userMapper::biUserEntityToDTO));
    }

    @Override
    public PageResult<UserListDTO> findAllList(Pageable pageable) {
        return PageResult.from(
                this.userRepository.findByBiCompany_Id(access.companyId(), pageable)
                        .map(userMapper::biUserEntityToListDTO));
    }

    @Override
    public BIUserDTO findById(Integer id) {
        return this.userMapper.biUserEntityToDTO(access.requireUser(id));
    }

    @Override
    public BIUserDTO save(BIUserDTO biUserDTO) {

        access.requireAdmin();
        access.requireGroup(biUserDTO.getUserGroupId());
        if (biUserDTO.getId() != null) throw new IllegalArgumentException("New users must not specify an id");
        if (biUserDTO.getVersion() != null) throw new IllegalArgumentException("New resources must not specify a version");
        int companyId = access.companyId();

        BIUserEntity entity = this.userMapper.dtoToBIUserEntity(biUserDTO);
        entity.setIsActive(true);
        entity.setPasswordUpdated(false);
        entity.setEmailVerified(false);
        entity.setBiCompany(BICompanyEntity.builder().id(companyId).build());
        entity.setBiUserGroupByUserGroup(access.requireGroup(biUserDTO.getUserGroupId()));
        com.msoft.mbi.data.security.PasswordPolicy.validate(biUserDTO.getPassword());
        entity.setPassword(passwordEncoder.encode(biUserDTO.getPassword()));

        final BIUserEntity biUser =  this.userRepository.saveAndFlush(entity);
        return this.userMapper.biUserEntityToDTO(biUser);
    }

    @Override
    public BIUserDTO update(Integer id, BIUserDTO biUserDTO) {
        access.requireAdmin();
        BIUserEntity user = access.requireUser(id);
        com.msoft.mbi.data.security.Versions.requireCurrent(biUserDTO.getVersion(), user.getVersion());
        applyProfile(user, biUserDTO);
        userRepository.saveAndFlush(user);

        return userMapper.biUserEntityToDTO(user);
    }

    @Override
    public BIUserDTO patch(Integer id, BIUserDTO biUserDTO) {
        return update(id, biUserDTO);
    }

    private void applyProfile(BIUserEntity user, BIUserDTO dto) {
        if (dto.getUserGroupId() != null) user.setBiUserGroupByUserGroup(access.requireGroup(dto.getUserGroupId()));
        if (dto.getFirstName() != null) user.setFirstName(dto.getFirstName());
        if (dto.getLastName() != null) user.setLastName(dto.getLastName());
        if (dto.getEmail() != null) user.setEmail(dto.getEmail());
        if (dto.getIsActive() != null) user.setIsActive(dto.getIsActive());
        if (dto.getDefaultPanel() != null) user.setDefaultPanel(dto.getDefaultPanel());
        if (dto.getPassword() != null) {
            com.msoft.mbi.data.security.PasswordPolicy.validate(dto.getPassword());
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
            user.setPasswordUpdated(true);
        }
    }

    @Override
    public void delete(BIUserDTO biUserDTO) {
        deleteById(biUserDTO.getId());
    }

    @Override
    public void deleteById(Integer id) {
        access.requireAdmin();
        this.userRepository.delete(access.requireUser(id));
    }

    @Override
    public BIUserDTO findByEmail(String email) {
        Optional<BIUserEntity> biUser  = this.userRepository.findByEmail(email);

        biUser.ifPresent(user -> access.requireCompany(user.getBiCompany().getId()));
        return this.userMapper.biUserEntityToDTO(biUser.orElse(null));
    }

    @Override
    public BIUserEntity findEntityByEmail(String email) {
        return this.userRepository.findByEmail(email)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("User not found: " + email));
    }

    @Override
    public int findUseridByEmail(String email) {
        return  this.userRepository.findUseridByEmail(email);

    }

    @Override
    public BIUserEntity getCurrentUser() {
        Authentication authentication = this.authenticationFacade.getAuthentication();
        String email = authentication.getName();

        return this.findEntityByEmail(email);
    }

    @Override
    public int getCurrentUserId() {
        Authentication authentication = this.authenticationFacade.getAuthentication();
        String email = authentication.getName();

        return this.findUseridByEmail(email);
    }

}
