package ro.utcluj.ssatr.gym_booking.web;

import jakarta.transaction.Transactional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.utcluj.ssatr.gym_booking.model.Equipment;
import ro.utcluj.ssatr.gym_booking.repository.BookingRepository;
import ro.utcluj.ssatr.gym_booking.repository.EquipmentRepository;
import ro.utcluj.ssatr.gym_booking.repository.UsageLogRepository;

import java.util.List;

@RestController
@RequestMapping("/api/reset")
public class ResetController {

    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final UsageLogRepository usageLogRepository;

    public ResetController(
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            UsageLogRepository usageLogRepository
    ) {
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.usageLogRepository = usageLogRepository;
    }

    @PostMapping("/equipment")
    @Transactional
    public ResponseEntity<String> resetEquipment() {
        return doReset();
    }

    @GetMapping("/equipment")
    @Transactional
    public ResponseEntity<String> resetEquipmentGet() {
        return doReset();
    }

    @Transactional
    private ResponseEntity<String> doReset() {
        try {
            // Șterge în ordine (foreign keys)
            usageLogRepository.deleteAll();
            bookingRepository.deleteAll();
            equipmentRepository.deleteAll();

            // Recrează aparatele cu nume noi (cu liniuță, litere mici)
            equipmentRepository.saveAll(List.of(
                    new Equipment("treadmill"),
                    new Equipment("bike"),
                    new Equipment("rowing-machine"),
                    new Equipment("bench-press"),
                    new Equipment("elliptical")
            ));

            return ResponseEntity.ok("Equipment reset complete! Aparate noi: treadmill, bike, rowing-machine, bench-press, elliptical");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Eroare la reset: " + e.getMessage());
        }
    }

    @GetMapping("/list")
    public ResponseEntity<?> listEquipment() {
        List<Equipment> all = equipmentRepository.findAll();
        List<String> names = all.stream().map(Equipment::getName).toList();
        return ResponseEntity.ok(names);
    }

    @GetMapping("/debug")
    public ResponseEntity<?> debug() {
        try {
            long equipmentCount = equipmentRepository.count();
            long bookingCount = bookingRepository.count();
            long usageLogCount = usageLogRepository.count();
            
            return ResponseEntity.ok(String.format(
                "Equipment: %d, Bookings: %d, UsageLogs: %d", 
                equipmentCount, bookingCount, usageLogCount
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }
}
