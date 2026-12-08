package com.lsb.portal.approval.repository;

import com.lsb.portal.approval.entity.RequestType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RequestTypeRepository extends JpaRepository<RequestType, String> {

    List<RequestType> findAllByOrderByCode();
}
