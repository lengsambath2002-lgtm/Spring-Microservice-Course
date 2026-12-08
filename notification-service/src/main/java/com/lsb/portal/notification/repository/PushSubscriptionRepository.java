package com.lsb.portal.notification.repository;

import com.lsb.portal.notification.entity.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    Optional<PushSubscription> findByEndpoint(String endpoint);

    List<PushSubscription> findByEmail(String email);

    List<PushSubscription> findByRolesContaining(String role);

    List<PushSubscription> findByDepartmentCode(String departmentCode);

    long countByEmail(String email);
}
