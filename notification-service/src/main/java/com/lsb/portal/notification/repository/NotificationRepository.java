package com.lsb.portal.notification.repository;

import com.lsb.portal.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByDedupeKey(String dedupeKey);

    // Mine = addressed to me, or to an audience I am in
    @Query("""
            select n from Notification n
            where (n.recipientEmail = :email or n.audience in :audiences)
              and (:unreadOnly = false
                   or (n.recipientEmail = :email and n.readAt is null)
                   or (n.audience in :audiences and not exists
                        (select r.id from NotificationRead r where r.notificationId = n.id and r.readerEmail = :email)))
            """)
    Page<Notification> inbox(String email, Collection<String> audiences, boolean unreadOnly, Pageable pageable);

    @Query("""
            select count(n) from Notification n
            where (n.recipientEmail = :email and n.readAt is null)
               or (n.audience in :audiences and not exists
                    (select r.id from NotificationRead r where r.notificationId = n.id and r.readerEmail = :email))
            """)
    long unreadCount(String email, Collection<String> audiences);

    @Query("""
            select n.id from Notification n
            where n.audience in :audiences and not exists
                (select r.id from NotificationRead r where r.notificationId = n.id and r.readerEmail = :email)
            """)
    List<Long> unreadBroadcastIds(String email, Collection<String> audiences);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.recipientEmail = :email and n.readAt is null")
    int markPersonalRead(String email, Instant now);

    @Modifying
    @Query("delete from Notification n where n.createdAt < :before")
    int deleteOlderThan(Instant before);
}
