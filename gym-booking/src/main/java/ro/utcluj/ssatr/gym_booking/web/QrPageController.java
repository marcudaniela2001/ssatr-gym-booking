package ro.utcluj.ssatr.gym_booking.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class QrPageController {

    @GetMapping("/qr/{equipment}")
    public String qrPage(@PathVariable String equipment){
        return "qr-equipment";
    }
}