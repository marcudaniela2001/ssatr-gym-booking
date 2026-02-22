package ro.utcluj.ssatr.gym_booking.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DatabaseMigration implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        try {
            // Adaugă coloana maintenance dacă nu există
            jdbcTemplate.execute(
                    "ALTER TABLE equipment ADD COLUMN IF NOT EXISTS maintenance BOOLEAN DEFAULT FALSE"
            );
            System.out.println("✅ Coloana 'maintenance' verificată/adăugată cu succes");
        } catch (Exception e) {
            System.err.println("⚠️ Eroare la migrare: " + e.getMessage());
        }
    }
}
