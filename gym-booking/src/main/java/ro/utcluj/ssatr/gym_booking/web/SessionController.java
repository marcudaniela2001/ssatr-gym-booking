package ro.utcluj.ssatr.gym_booking.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ro.utcluj.ssatr.gym_booking.model.Booking;
import ro.utcluj.ssatr.gym_booking.model.Equipment;
import ro.utcluj.ssatr.gym_booking.model.UsageLog;
import ro.utcluj.ssatr.gym_booking.repository.BookingRepository;
import ro.utcluj.ssatr.gym_booking.repository.EquipmentRepository;
import ro.utcluj.ssatr.gym_booking.repository.UsageLogRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/session")
public class SessionController {

    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final UsageLogRepository usageLogRepository;

    // Sesiuni active: equipment name -> SessionInfo
    private final Map<String, SessionInfo> activeSessions = new ConcurrentHashMap<>();

    // Grace period (pauză) după oprirea sesiunii: equipment name -> end time
    private final Map<String, LocalDateTime> gracePeriods = new ConcurrentHashMap<>();

    public SessionController(
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            UsageLogRepository usageLogRepository
    ) {
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.usageLogRepository = usageLogRepository;
    }

    // ===== START SESSION =====
    @PostMapping("/start")
    public ResponseEntity<String> start(@RequestBody SessionStartRequest req) {
        String equipmentName = req.getEquipment();
        String userName = req.getName();

        if (equipmentName == null || equipmentName.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește numele aparatului");
        }
        if (userName == null || userName.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește numele utilizatorului");
        }

        Equipment equipment = equipmentRepository.findByNameIgnoreCase(equipmentName)
                .orElse(null);

        if (equipment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Aparat necunoscut: " + equipmentName);
        }

        LocalDateTime now = LocalDateTime.now();

        // 1. Verifică dacă e în grace period (PAUZA)
        LocalDateTime graceEnd = gracePeriods.get(equipmentName);
        if (graceEnd != null && now.isBefore(graceEnd)) {
            long secLeft = java.time.Duration.between(now, graceEnd).getSeconds();
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("PAUZA 5 MINUTE (mai sunt " + secLeft + " sec)");
        }

        // 2. Verifică dacă există sesiune activă
        SessionInfo existing = activeSessions.get(equipmentName);
        if (existing != null && now.isBefore(existing.endTime)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Aparat ocupat de " + existing.userName);
        }

        // 3. Verifică dacă există rezervare activă
        Booking activeReservation = findActiveReservation(equipment, now);
        if (activeReservation != null) {
            // Dacă rezervarea nu e pe numele utilizatorului curent
            if (!activeReservation.getReservedByName().equalsIgnoreCase(userName)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body("REZERVAT DE: " + activeReservation.getReservedByName());
            }
            // Rezervarea e pe numele utilizatorului -> pornește sesiunea
        }

        // 4. Pornește sesiunea (60 min)
        LocalDateTime endTime = now.plusMinutes(60);
        SessionInfo session = new SessionInfo(userName, now, endTime);
        activeSessions.put(equipmentName, session);

        // 5. Șterge rezervarea dacă există (utilizatorul și-a folosit rezervarea)
        if (activeReservation != null) {
            bookingRepository.delete(activeReservation);
        }

        // 6. Salvează în UsageLog
        UsageLog log = new UsageLog(equipment, userName, now);
        usageLogRepository.save(log);

        return ResponseEntity.ok("STARTED");
    }

    // ===== STOP SESSION =====
    @PostMapping("/stop")
    public ResponseEntity<String> stop(@RequestBody SessionStartRequest req) {
        String equipmentName = req.getEquipment();
        String userName = req.getName();

        if (equipmentName == null || equipmentName.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește numele aparatului");
        }
        if (userName == null || userName.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește numele utilizatorului");
        }

        SessionInfo session = activeSessions.get(equipmentName);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Nicio sesiune activă");
        }

        // Verifică dacă utilizatorul curent e cel care a pornit sesiunea
        if (!session.userName.equalsIgnoreCase(userName)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Nu poți opri sesiunea altcuiva");
        }

        // Oprește sesiunea
        activeSessions.remove(equipmentName);

        // Pornește grace period (5 min)
        LocalDateTime graceEnd = LocalDateTime.now().plusMinutes(5);
        gracePeriods.put(equipmentName, graceEnd);

        // Șterge rezervarea utilizatorului dacă există
        Equipment equipment = equipmentRepository.findByNameIgnoreCase(equipmentName).orElse(null);
        if (equipment != null) {
            LocalDateTime now = LocalDateTime.now();
            Booking activeReservation = findActiveReservation(equipment, now);
            if (activeReservation != null && activeReservation.getReservedByName().equalsIgnoreCase(userName)) {
                bookingRepository.delete(activeReservation);
            }
        }

        return ResponseEntity.ok("STOPPED");
    }

    // ===== STATUS =====
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status(@RequestParam String equipment) {
        if (equipment == null || equipment.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Lipsește parametrul equipment"));
        }

        Equipment eq = equipmentRepository.findByNameIgnoreCase(equipment).orElse(null);
        if (eq == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Aparat necunoscut: " + equipment));
        }

        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> response = new HashMap<>();

        // 1. Verifică grace period (PAUZA) - prioritate maximă
        LocalDateTime graceEnd = gracePeriods.get(equipment);
        if (graceEnd != null && now.isBefore(graceEnd)) {
            long secLeft = java.time.Duration.between(now, graceEnd).getSeconds();
            response.put("status", "PAUZA");
            response.put("remainingSec", secLeft);
            response.put("currentUser", null);
            response.put("reservedBy", null);
            response.put("totalBookingsToday", countTodayBookings(eq));
            response.put("usageCount", countTodayUsage(eq));
            return ResponseEntity.ok(response);
        } else {
            // Curăță grace period expirat
            gracePeriods.remove(equipment);
        }

        // 2. Verifică sesiune activă (OCUPAT)
        SessionInfo session = activeSessions.get(equipment);
        if (session != null && now.isBefore(session.endTime)) {
            long secLeft = java.time.Duration.between(now, session.endTime).getSeconds();
            response.put("status", "OCUPAT");
            response.put("remainingSec", secLeft);
            response.put("currentUser", session.userName);
            response.put("reservedBy", null);
            response.put("totalBookingsToday", countTodayBookings(eq));
            response.put("usageCount", countTodayUsage(eq));
            return ResponseEntity.ok(response);
        } else {
            // Curăță sesiune expirată
            activeSessions.remove(equipment);
        }

        // 3. Verifică rezervare activă (REZERVAT)
        Booking activeReservation = findActiveReservation(eq, now);
        if (activeReservation != null) {
            response.put("status", "REZERVAT");
            response.put("remainingSec", 0);
            response.put("currentUser", null);
            response.put("reservedBy", activeReservation.getReservedByName());
            response.put("totalBookingsToday", countTodayBookings(eq));
            response.put("usageCount", countTodayUsage(eq));
            return ResponseEntity.ok(response);
        }

        // 4. Liber
        response.put("status", "LIBER");
        response.put("remainingSec", 0);
        response.put("currentUser", null);
        response.put("reservedBy", null);
        response.put("totalBookingsToday", countTodayBookings(eq));
        response.put("usageCount", countTodayUsage(eq));
        return ResponseEntity.ok(response);
    }

    // ===== RESERVATIONS (GET) =====
    @GetMapping("/reservations")
    public ResponseEntity<?> getReservations(@RequestParam String equipment) {
        Equipment eq = equipmentRepository.findByNameIgnoreCase(equipment).orElse(null);
        if (eq == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Aparat necunoscut"));
        }

        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        List<Booking> bookings = bookingRepository.findByEquipmentAndDay(eq, dayStart, dayEnd);

        List<Map<String, Object>> result = new ArrayList<>();
        for (Booking b : bookings) {
            Map<String, Object> item = new HashMap<>();
            item.put("name", b.getReservedByName());
            item.put("startTime", b.getStartTime().toString());
            item.put("endTime", b.getEndTime().toString());
            result.add(item);
        }

        return ResponseEntity.ok(result);
    }

    // ===== RESERVE (POST) =====
    @PostMapping("/reserve")
    public ResponseEntity<String> reserve(@RequestBody ReservationRequest req) {
        String equipmentName = req.getEquipment();
        String userName = req.getName();
        String startTimeStr = req.getStartTime();
        String endTimeStr = req.getEndTime();

        if (equipmentName == null || equipmentName.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește numele aparatului");
        }
        if (userName == null || userName.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește numele utilizatorului");
        }
        if (startTimeStr == null || startTimeStr.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește ora de început");
        }
        if (endTimeStr == null || endTimeStr.isBlank()) {
            return ResponseEntity.badRequest().body("Lipsește ora de sfârșit");
        }

        Equipment equipment = equipmentRepository.findByNameIgnoreCase(equipmentName).orElse(null);
        if (equipment == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Aparat necunoscut: " + equipmentName);
        }

        // Parse datetime (acceptă ambele formate)
        LocalDateTime startTime;
        LocalDateTime endTime;
        try {
            startTime = parseDateTime(startTimeStr);
            endTime = parseDateTime(endTimeStr);
        } catch (DateTimeParseException e) {
            return ResponseEntity.badRequest().body("Format dată invalid: " + e.getMessage());
        }

        LocalDateTime now = LocalDateTime.now();

        // Validări
        if (endTime.isBefore(startTime) || endTime.isEqual(startTime)) {
            return ResponseEntity.badRequest().body("Ora sfârșit trebuie să fie după ora început");
        }

        // Validare: nu în trecut (cu 1 min grace)
        if (startTime.isBefore(now.minusMinutes(1))) {
            return ResponseEntity.badRequest().body("Nu poți rezerva în trecut");
        }

        // Validare: max 60 min
        long durationMinutes = java.time.Duration.between(startTime, endTime).toMinutes();
        if (durationMinutes > 60) {
            return ResponseEntity.badRequest().body("Durata maximă: 60 minute");
        }

        // Validare: între 08:00 - 22:00
        LocalTime startTimeOfDay = startTime.toLocalTime();
        LocalTime endTimeOfDay = endTime.toLocalTime();
        LocalTime openTime = LocalTime.of(8, 0);
        LocalTime closeTime = LocalTime.of(22, 0);

        if (startTimeOfDay.isBefore(openTime) || endTimeOfDay.isAfter(closeTime)) {
            return ResponseEntity.badRequest().body("Rezervările sunt permise doar între 08:00 - 22:00");
        }

        // Validare: verifică overlap cu alte rezervări (inclusiv grace period de 5 min)
        LocalDateTime startWithGrace = startTime.minusMinutes(5);
        LocalDateTime endWithGrace = endTime.plusMinutes(5);

        List<Booking> overlapping = bookingRepository.findByEquipmentAndTimeOverlap(
                equipment, startWithGrace, endWithGrace
        );

        if (!overlapping.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Interval deja rezervat (inclusiv 5 min pauză)");
        }

        // Creează rezervarea
        Booking booking = new Booking();
        booking.setEquipment(equipment);
        booking.setReservedByName(userName);
        booking.setStartTime(startTime);
        booking.setEndTime(endTime);
        bookingRepository.save(booking);

        return ResponseEntity.ok("REZERVAT");
    }

    // ===== ANALYTICS =====
    @GetMapping("/analytics")
    public ResponseEntity<?> analytics(@RequestParam String equipment) {
        Equipment eq = equipmentRepository.findByNameIgnoreCase(equipment).orElse(null);
        if (eq == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Aparat necunoscut"));
        }

        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        // Total usage today
        long totalUsage = usageLogRepository.countByEquipmentAndDay(eq, dayStart, dayEnd);

        // Utilization by hour (8:00 - 22:00)
        Map<Integer, Long> utilizationByHour = new HashMap<>();
        for (int hour = 8; hour <= 22; hour++) {
            LocalDateTime hourStart = today.atTime(hour, 0);
            LocalDateTime hourEnd = hourStart.plusHours(1);
            long count = usageLogRepository.countByEquipmentAndDay(eq, hourStart, hourEnd);
            utilizationByHour.put(hour, count);
        }

        // Peak hours (top 3)
        List<Integer> peakHours = utilizationByHour.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();

        // Average wait time (estimate based on usage frequency)
        double avgWaitTime = totalUsage > 0 ? (14.0 * 60) / totalUsage : 0; // 14 hours / usage count

        // Current queue size
        long queueSize = bookingRepository.countByEquipment(eq);

        // Is currently in use
        LocalDateTime now = LocalDateTime.now();
        SessionInfo session = activeSessions.get(equipment);
        boolean isInUse = session != null && now.isBefore(session.endTime);

        Map<String, Object> response = new HashMap<>();
        response.put("totalUsageToday", totalUsage);
        response.put("utilizationByHour", utilizationByHour);
        response.put("peakHours", peakHours);
        response.put("avgWaitTimeMinutes", Math.round(avgWaitTime));
        response.put("currentQueueSize", queueSize);
        response.put("isCurrentlyInUse", isInUse);

        return ResponseEntity.ok(response);
    }

    // ===== HELPER METHODS =====

    private Booking findActiveReservation(Equipment equipment, LocalDateTime now) {
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        List<Booking> bookings = bookingRepository.findByEquipmentAndDay(equipment, dayStart, dayEnd);

        for (Booking b : bookings) {
            if (!now.isBefore(b.getStartTime()) && now.isBefore(b.getEndTime())) {
                return b;
            }
        }
        return null;
    }

    private long countTodayBookings(Equipment equipment) {
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        return bookingRepository.findByEquipmentAndDay(equipment, dayStart, dayEnd).size();
    }

    private long countTodayUsage(Equipment equipment) {
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        return usageLogRepository.countByEquipmentAndDay(equipment, dayStart, dayEnd);
    }

    private LocalDateTime parseDateTime(String dateTimeStr) {
        // Încearcă format "2026-02-22T20:50"
        try {
            return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException e1) {
            // Încearcă format "2026-02-22T20:50:00"
            try {
                return LocalDateTime.parse(dateTimeStr);
            } catch (DateTimeParseException e2) {
                throw new DateTimeParseException("Format invalid: " + dateTimeStr, dateTimeStr, 0);
            }
        }
    }

    // ===== INNER CLASSES =====

    static class SessionInfo {
        String userName;
        LocalDateTime startTime;
        LocalDateTime endTime;

        SessionInfo(String userName, LocalDateTime startTime, LocalDateTime endTime) {
            this.userName = userName;
            this.startTime = startTime;
            this.endTime = endTime;
        }
    }

    static class ReservationRequest {
        private String equipment;
        private String name;
        private String startTime;
        private String endTime;

        public String getEquipment() { return equipment; }
        public void setEquipment(String equipment) { this.equipment = equipment; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getStartTime() { return startTime; }
        public void setStartTime(String startTime) { this.startTime = startTime; }

        public String getEndTime() { return endTime; }
        public void setEndTime(String endTime) { this.endTime = endTime; }
    }
}
