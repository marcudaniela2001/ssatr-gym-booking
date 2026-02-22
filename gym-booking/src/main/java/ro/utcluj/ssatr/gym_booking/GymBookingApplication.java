package ro.utcluj.ssatr.gym_booking;

//import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

//@EnableRabbit
@SpringBootApplication
public class GymBookingApplication {

    public static void main(String[] args) {
        SpringApplication.run(GymBookingApplication.class, args);
    }
}
