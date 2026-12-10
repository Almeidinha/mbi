package com.msoft.mbi.data.repositories;

import com.msoft.mbi.data.api.dtos.indicators.BIIndInfoDTO;
import com.msoft.mbi.data.api.dtos.indicators.BIIndSummary;
import com.msoft.mbi.model.BIIndEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface BIIndRepository extends JpaRepository<BIIndEntity, Integer> {

    @Query(value = "SELECT new com.msoft.mbi.data.api.dtos.indicators.BIIndInfoDTO(bi.id, bi.companyIdByCompany.id, bi.name, ba.id, ba.description) " +
            " FROM BIIndEntity bi " +
            " JOIN BIAreaEntity ba ON bi.biAreaByArea.id = ba.id ")
    List<BIIndInfoDTO> getIndicatorListDescription();

    <T> List<T> findBy(Class<T> type);

    List<BIIndSummary> findAllProjectedBy();

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"biAreaByArea", "companyIdByCompany"})
    @Query("SELECT bi FROM BIIndEntity bi WHERE bi.companyIdByCompany.id = :companyId AND " +
            "(:admin = true OR EXISTS (SELECT ui FROM BIUserIndEntity ui WHERE ui.indicatorId = bi.id AND ui.userId = :userId) " +
            "OR EXISTS (SELECT gi FROM BIUserGroupIndEntity gi WHERE gi.indicatorId = bi.id AND gi.userGroupId = :groupId))")
    List<BIIndEntity> findVisible(@Param("companyId") Integer companyId, @Param("userId") Integer userId,
                                @Param("groupId") Integer groupId, @Param("admin") boolean admin);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"biAreaByArea", "companyIdByCompany"})
    @Query("SELECT bi FROM BIIndEntity bi WHERE bi.companyIdByCompany.id = :companyId AND " +
            "(:admin = true OR EXISTS (SELECT ui FROM BIUserIndEntity ui WHERE ui.indicatorId = bi.id AND ui.userId = :userId) " +
            "OR EXISTS (SELECT gi FROM BIUserGroupIndEntity gi WHERE gi.indicatorId = bi.id AND gi.userGroupId = :groupId))")
    org.springframework.data.domain.Page<BIIndEntity> findVisible(@Param("companyId") Integer companyId, @Param("userId") Integer userId,
                                @Param("groupId") Integer groupId, @Param("admin") boolean admin, org.springframework.data.domain.Pageable pageable);

    <T> List<T> findByIdIn(java.util.Collection<Integer> ids, Class<T> type);
    boolean existsByConnectionId(java.util.UUID connectionId);
}
