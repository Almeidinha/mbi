package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.BIAreaDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.model.BIAreaEntity;

import org.springframework.data.domain.Pageable;

public interface BIAreaService extends CrudService<BIAreaEntity, Integer> {

    PageResult<BIAreaDTO> findAll(Pageable pageable);
}
