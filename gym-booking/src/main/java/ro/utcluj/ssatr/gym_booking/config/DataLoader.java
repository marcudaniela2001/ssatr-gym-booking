package ro.utcluj.ssatr.gym_booking.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ro.utcluj.ssatr.gym_booking.model.Equipment;
import ro.utcluj.ssatr.gym_booking.repository.EquipmentRepository;

@Configuration
public class DataLoader {

    @Bean
    CommandLineRunner loadData(EquipmentRepository repo) {
        return args -> {

            if (repo.count() == 0) {

                repo.save(new Equipment("treadmill"));
                repo.save(new Equipment("bike"));
                repo.save(new Equipment("rowing-machine"));
                repo.save(new Equipment("bench-press"));
                repo.save(new Equipment("elliptical"));

            }
        };
    }
}