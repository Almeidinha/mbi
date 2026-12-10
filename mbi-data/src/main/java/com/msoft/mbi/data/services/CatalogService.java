package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.BIAreaDTO;
import com.msoft.mbi.data.api.dtos.BITenantDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.indicators.BIIndInfoDTO;
import com.msoft.mbi.data.api.dtos.user.*;
import com.msoft.mbi.data.api.mapper.BITenantMapper;
import com.msoft.mbi.data.api.mapper.indicators.BIIndInfoMapper;
import com.msoft.mbi.data.api.mapper.user.*;
import com.msoft.mbi.data.repositories.*;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CatalogService {
    private final AccessPolicy access;
    private final BIIndRepository indicators;
    private final BIUserRepository users;
    private final BIUserGroupRepository groups;
    private final BIAreaRepository areas;
    private final BITenantRepository connections;
    private final BIIndInfoMapper indicatorMapper;
    private final BIUserMapper userMapper;
    private final BIUserGroupMapper groupMapper;
    private final BITenantMapper tenantMapper;

    private static Pageable page(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE)
            throw new IllegalArgumentException("page must be nonnegative and size between 1 and 100");
        return PageRequest.of(page, size, Sort.by("id").ascending());
    }

    public PageResult<BIIndInfoDTO> indicators(int page, int size) {
        Pageable request = page(page, size);
        BIUserEntity user = access.currentUser();
        return PageResult.from(indicators.findVisible(user.getBiCompany().getId(), user.getId(),
                user.getBiUserGroupByUserGroup().getId(), access.isAdmin(), request).map(indicatorMapper::biEntityToDTO));
    }
    public PageResult<BIUserDTO> users(int page, int size) {
        Pageable request = page(page, size);
        return PageResult.from(users.findByBiCompany_Id(access.companyId(), request).map(userMapper::biUserEntityToDTO));
    }
    public PageResult<BIUserGroupDTO> groups(int page, int size) {
        Pageable request = page(page, size);
        return PageResult.from(groups.findDistinctByBiCompanies_Id(access.companyId(), request).map(groupMapper::biUserGroupEntityToDTO));
    }
    public PageResult<BIAreaDTO> areas(int page, int size) {
        Pageable request = page(page, size);
        return PageResult.from(areas.findByCompanyId(access.companyId(), request)
                .map(area -> new BIAreaDTO(area.getId(), area.getVersion() == null ? null : area.getVersion().intValue(), area.getCompanyId(), area.getDescription())));
    }
    public PageResult<BITenantDTO> connections(int page, int size) {
        Pageable request = page(page, size);
        access.requireAdmin();
        return PageResult.from(connections.findByCompanyId(access.companyId(), request)
                .map(tenantMapper::biEntityToDTO));
    }
}
