package com.lsb.portal.attendance.repository;

import com.lsb.portal.attendance.entity.OfficeLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OfficeLocationRepository extends JpaRepository<OfficeLocation, Long> {

    List<OfficeLocation> findAllByOrderByName();

    List<OfficeLocation> findByActiveTrue();

    boolean existsByNameIgnoreCase(String name);
}
