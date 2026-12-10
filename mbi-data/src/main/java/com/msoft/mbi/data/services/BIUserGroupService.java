package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.user.BIUserGroupDTO;

import org.springframework.data.domain.Pageable;
import java.util.List;

public interface BIUserGroupService extends CrudService<BIUserGroupDTO, Integer> {

    public List<BIUserGroupDTO> findByBiCompanies();

    public PageResult<BIUserGroupDTO> findByBiCompanies(Pageable pageable);
}
