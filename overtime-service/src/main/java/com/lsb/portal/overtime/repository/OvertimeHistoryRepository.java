package com.lsb.portal.overtime.repository;

import com.lsb.portal.overtime.entity.OvertimeHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OvertimeHistoryRepository extends JpaRepository<OvertimeHistory, Long> {

    List<OvertimeHistory> findByRequestIdOrderByAtAscIdAsc(Long requestId);
}
