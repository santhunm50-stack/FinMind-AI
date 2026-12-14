package com.finmind.finmind.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.finmind.finmind.entity.Notification;

@Repository
public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    List<Notification> findByUser_IdOrderByCreatedAtDesc(
            Long userId
    );

    List<Notification> findTop100ByUser_IdOrderByCreatedAtDesc(
            Long userId
    );

    long countByUser_IdAndReadFalse(Long userId);

    Optional<Notification> findByIdAndUser_Id(
            Long notificationId,
            Long userId
    );

    boolean existsByDeduplicationKey(String key);

    List<Notification>
    findTop100ByEmailSentFalseAndUser_EmailVerifiedTrueOrderByCreatedAtAsc();
}