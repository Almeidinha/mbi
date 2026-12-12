package com.msoft.mbi.data.api.mapper;

import com.msoft.mbi.data.api.dtos.BITenantDTO;
import com.msoft.mbi.data.api.dtos.ConnectionListDTO;
import com.msoft.mbi.model.BITenantEntity;
import com.msoft.mbi.model.support.DatabaseType;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(componentModel = "spring")
public interface BITenantMapper {

    BITenantMapper BI_TENANT_MAPPER = Mappers.getMapper(BITenantMapper.class);

    @Mapping(target = "databaseType", source = "databaseTypeValue", qualifiedByName = "databaseTypeValueToDatabaseType")
    BITenantDTO biEntityToDTO(BITenantEntity entity);

    @Mapping(target = "databaseTypeValue", source = "databaseType", qualifiedByName = "databaseTypeToDatabaseTypeValue")
    BITenantEntity dtoToEntity(BITenantDTO dto);

    @org.mapstruct.BeanMapping(nullValuePropertyMappingStrategy = org.mapstruct.NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "companyId", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "databaseType", ignore = true)
    void updateEntityFromDto(BITenantDTO dto, @org.mapstruct.MappingTarget BITenantEntity entity);

    List<BITenantDTO> listEntityToDTOs(List<BITenantEntity> entities);

    @Mapping(target = "databaseType", source = "databaseTypeValue", qualifiedByName = "databaseTypeValueToDatabaseType")
    ConnectionListDTO biEntityToListDTO(BITenantEntity entity);

    List<ConnectionListDTO> entityListToListDTOs(List<BITenantEntity> entities);

    @Named("databaseTypeValueToDatabaseType")
    default DatabaseType databaseTypeValueToDatabaseType(Integer value) {
        return value == null ? null : DatabaseType.of(value);
    }

    @Named("databaseTypeToDatabaseTypeValue")
    default Integer databaseTypeToDatabaseTypeValue(DatabaseType type) {
        return type == null ? null : type.getDatabaseType();
    }
}
