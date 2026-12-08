package com.lsb.portal.notification.repository;

import com.lsb.portal.notification.entity.NotificationRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface NotificationReadRepository extends JpaRepository<NotificationRead, Long> {

    boolean existsByNotificationIdAndReaderEmail(Long notificationId, String readerEmail);

    @Query("select r.notificationId from NotificationRead r where r.readerEmail = :email and r.notificationId in :ids")
    List<Long> readIds(String email, Collection<Long> ids);

    @Modifying
    @Query("delete from NotificationRead r where not exists (select n.id from Notification n where n.id = r.notificationId)")
    int deleteOrphans();
}
