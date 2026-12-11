package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.user.BIUserDTO;
import com.msoft.mbi.data.api.dtos.user.UserListDTO;
import com.msoft.mbi.model.BIUserEntity;

import org.springframework.data.domain.Pageable;

public interface BIUserService extends CrudService<BIUserDTO, Integer> {
    BIUserDTO findByEmail(String email);

    BIUserEntity findEntityByEmail(String email);

    PageResult<BIUserDTO> findAll(Pageable pageable);

    PageResult<UserListDTO> findAllList(Pageable pageable);

    BIUserDTO patch(Integer id, BIUserDTO biUserDTO);

    int findUseridByEmail(String email);

    public BIUserEntity getCurrentUser();

    public int getCurrentUserId();
}
