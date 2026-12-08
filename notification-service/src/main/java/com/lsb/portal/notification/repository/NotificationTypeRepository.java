package com.lsb.portal.notification.repository;

import com.lsb.portal.notification.entity.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationTypeRepository extends JpaRepository<NotificationType, String> {
}
