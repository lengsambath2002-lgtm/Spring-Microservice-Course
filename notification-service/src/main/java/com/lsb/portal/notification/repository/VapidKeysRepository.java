package com.lsb.portal.notification.repository;

import com.lsb.portal.notification.entity.VapidKeys;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VapidKeysRepository extends JpaRepository<VapidKeys, Long> {
}
