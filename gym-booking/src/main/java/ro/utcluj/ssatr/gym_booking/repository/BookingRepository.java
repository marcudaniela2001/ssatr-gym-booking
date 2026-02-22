package ro.utcluj.ssatr.gym_booking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.utcluj.ssatr.gym_booking.model.Booking;
import ro.utcluj.ssatr.gym_booking.model.Equipment;

import java.time.LocalDateTime;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
        SELECT b FROM Booking b
        WHERE b.equipment = :equipment
        AND b.startTime < :end
        AND b.endTime > :start
    """)
    List<Booking> findByEquipmentAndTimeOverlap(
            Equipment equipment,
            LocalDateTime start,
            LocalDateTime end
    );

    @Query("""
        SELECT b FROM Booking b
        WHERE b.equipment = :equipment
        AND b.startTime >= :dayStart
        AND b.startTime < :dayEnd
    """)
    List<Booking> findByEquipmentAndDay(
            Equipment equipment,
            LocalDateTime dayStart,
            LocalDateTime dayEnd
    );

    long countByEquipment(Equipment equipment);
}