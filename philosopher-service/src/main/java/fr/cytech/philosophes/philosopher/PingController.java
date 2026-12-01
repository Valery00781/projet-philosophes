package fr.cytech.philosophes.philosopher;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PingController {

    @Value("${spring.application.name}")
    private String nom;

    @Value("${server.port}")
    private int port;

    @GetMapping("/ping")
    public String ping() {
        return nom + " OK (port " + port + ")";
    }
}