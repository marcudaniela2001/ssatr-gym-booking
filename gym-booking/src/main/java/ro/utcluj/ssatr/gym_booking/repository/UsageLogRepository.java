package ro.utcluj.ssatr.gym_booking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.utcluj.ssatr.gym_booking.model.Equipment;
import ro.utcluj.ssatr.gym_booking.model.UsageLog;

import java.time.LocalDateTime;

public interface UsageLogRepository extends JpaRepository<UsageLog, Long> {
    
    @Query("""
        SELECT COUNT(u) FROM UsageLog u
        WHERE u.equipment = :equipment
        AND u.startedAt >= :dayStart
        AND u.startedAt < :dayEnd
    """)
    long countByEquipmentAndDay(
            Equipment equipment,
            LocalDateTime dayStart,
            LocalDateTime dayEnd
    );
}
