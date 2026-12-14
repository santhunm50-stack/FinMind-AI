package com.finmind.finmind.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.finmind.finmind.entity.Reminder;

@Repository
public interface ReminderRepository
        extends JpaRepository<Reminder, Long> {

    List<Reminder> findByUser_IdOrderByDueDateAsc(Long userId);

    List<Reminder> findByDoneFalseAndDueDate(LocalDate dueDate);

    java.util.Optional<Reminder> findByIdAndUser_Id(
            Long id,
            Long userId
    );
}