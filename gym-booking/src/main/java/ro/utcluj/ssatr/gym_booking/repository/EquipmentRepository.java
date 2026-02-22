package ro.utcluj.ssatr.gym_booking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.utcluj.ssatr.gym_booking.model.Equipment;

import java.util.Optional;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    // 🔵 Caută aparat după nume
    Optional<Equipment> findByName(String name);

    // 🔵 Caută aparat după nume (case-insensitive)
    Optional<Equipment> findByNameIgnoreCase(String name);

}