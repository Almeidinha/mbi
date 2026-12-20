package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BICommentsEntity;
import com.msoft.mbi.model.BICommentsPK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BICommentsRepository extends JpaRepository<BICommentsEntity, BICommentsPK> {

    List<BICommentsEntity> findByIndicatorIdOrderByCreatedAtAsc(int indicatorId);

    @Query("select max(c.id) from BICommentsEntity c where c.indicatorId = :indicatorId")
    Integer maximumId(@Param("indicatorId") int indicatorId);
}
