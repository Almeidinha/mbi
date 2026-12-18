package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIIndAlertColorEntity;
import com.msoft.mbi.model.BIIndAlertColorPK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BIIndAlertColorRepository extends JpaRepository<BIIndAlertColorEntity, BIIndAlertColorPK> {

    List<BIIndAlertColorEntity> findByIndicatorIdOrderByAlertSequenceAsc(int indicatorId);

    java.util.Optional<BIIndAlertColorEntity> findByIndicatorIdAndAlertSequence(int indicatorId, int alertSequence);

    @Query("select max(a.alertSequence) from BIIndAlertColorEntity a where a.indicatorId = :indicatorId")
    Integer maximumSequence(@Param("indicatorId") int indicatorId);
}
