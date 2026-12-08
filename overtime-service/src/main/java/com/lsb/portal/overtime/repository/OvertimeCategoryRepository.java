package com.lsb.portal.overtime.repository;

import com.lsb.portal.overtime.entity.OvertimeCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OvertimeCategoryRepository extends JpaRepository<OvertimeCategory, String> {

    List<OvertimeCategory> findAllByOrderByCode();

    List<OvertimeCategory> findByActiveTrueOrderByCode();
}
