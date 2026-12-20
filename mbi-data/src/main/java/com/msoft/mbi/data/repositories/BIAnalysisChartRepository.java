package com.msoft.mbi.data.repositories;

import com.msoft.mbi.model.BIAnalysisChartEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BIAnalysisChartRepository extends JpaRepository<BIAnalysisChartEntity, Long> {

    List<BIAnalysisChartEntity> findByIndicatorIdOrderBySequenceAscIdAsc(int indicatorId);

    List<BIAnalysisChartEntity> findByIndicatorId(int indicatorId);
}
