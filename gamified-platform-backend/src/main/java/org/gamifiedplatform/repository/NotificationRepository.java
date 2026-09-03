package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientEmailOrderByCreatedAtDesc(String email);
    List<Notification> findByRecipientEmailAndIsReadFalseOrderByCreatedAtDesc(String email);
    long countByRecipientEmailAndIsReadFalse(String email);
}
