package ro.utcluj.ssatr.gym_booking.web;

import org.springframework.web.bind.annotation.*;
import ro.utcluj.ssatr.gym_booking.repository.EquipmentRepository;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentRepository equipmentRepository;

    public EquipmentController(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    // ✅ returnează doar numele aparatelor
    @GetMapping
    public List<String> getAll() {
        return equipmentRepository.findAll()
                .stream()
                .map(eq -> eq.getName())
                .collect(Collectors.toList());
    }
}