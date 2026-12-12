package com.msoft.mbi.data.api.mapper;

import com.msoft.mbi.data.api.dtos.BIAreaDTO;
import com.msoft.mbi.model.BIAreaEntity;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(componentModel = "spring")
public interface BIAreaMapper {

    BIAreaMapper BI_AREA_MAPPER = Mappers.getMapper(BIAreaMapper.class);

    BIAreaDTO biEntityToDTO(BIAreaEntity entity);

    BIAreaEntity dtoToEntity(BIAreaDTO dto);

    List<BIAreaDTO> listEntityToDTOs(List<BIAreaEntity> entities);
}
