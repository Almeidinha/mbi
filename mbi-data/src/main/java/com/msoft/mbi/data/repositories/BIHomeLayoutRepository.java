package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIHomeLayoutEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BIHomeLayoutRepository extends JpaRepository<BIHomeLayoutEntity, Long> {
    Optional<BIHomeLayoutEntity> findByCompanyId(Integer companyId);
}
