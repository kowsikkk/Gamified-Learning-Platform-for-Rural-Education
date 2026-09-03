package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.Notification;
import org.gamifiedplatform.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepo;

    public Notification send(String recipientEmail, String recipientRole, String title, String message, String type, String linkUrl) {
        if (recipientEmail == null || recipientEmail.isBlank()) return null;
        Notification notification = Notification.builder()
                .recipientEmail(recipientEmail)
                .recipientRole(recipientRole)
                .title(title)
                .message(message)
                .type(type)
                .linkUrl(linkUrl)
                .isRead(false)
                .createdAt(LocalDateTime.now())
                .build();
        return notificationRepo.save(notification);
    }

    public List<Notification> getNotificationsForUser(String email) {
        return notificationRepo.findByRecipientEmailOrderByCreatedAtDesc(email);
    }

    public List<Notification> getUnreadNotificationsForUser(String email) {
        return notificationRepo.findByRecipientEmailAndIsReadFalseOrderByCreatedAtDesc(email);
    }

    public long getUnreadCount(String email) {
        return notificationRepo.countByRecipientEmailAndIsReadFalse(email);
    }

    @Transactional
    public void markAsRead(Long id, String email) {
        notificationRepo.findById(id).ifPresent(n -> {
            if (n.getRecipientEmail().equalsIgnoreCase(email)) {
                n.setIsRead(true);
                notificationRepo.save(n);
            }
        });
    }

    @Transactional
    public void markAllAsRead(String email) {
        List<Notification> list = notificationRepo.findByRecipientEmailAndIsReadFalseOrderByCreatedAtDesc(email);
        list.forEach(n -> n.setIsRead(true));
        notificationRepo.saveAll(list);
    }
}
