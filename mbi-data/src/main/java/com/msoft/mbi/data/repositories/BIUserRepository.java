package com.msoft.mbi.data.repositories;

import com.msoft.mbi.data.api.dtos.user.BIUserSummary;
import com.msoft.mbi.model.BIUserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BIUserRepository extends JpaRepository<BIUserEntity, Integer> {
    Optional<BIUserEntity> findByEmail(String email);

    @Query("SELECT id FROM BIUserEntity WHERE email = :email")
    int findUseridByEmail(@Param("email") String email);

    Optional<BIUserSummary> findUserSummaryByEmail(String email);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"biCompany", "biUserGroupByUserGroup"})
    java.util.List<BIUserEntity> findByBiCompany_Id(Integer companyId);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"biCompany", "biUserGroupByUserGroup"})
    org.springframework.data.domain.Page<BIUserEntity> findByBiCompany_Id(Integer companyId, org.springframework.data.domain.Pageable pageable);
}
