// package com.timber_backend.timbermanagement;

// import org.springframework.boot.SpringApplication;
// import org.springframework.boot.autoconfigure.SpringBootApplication;

// @SpringBootApplication
// public class TimbermanagementApplication {

// 	public static void main(String[] args) {
// 		SpringApplication.run(TimbermanagementApplication.class, args);
// 	}

// }


package com.timber_backend.timbermanagement;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/")
    public Map<String, String> home() {
        return Map.of(
            "status", "UP",
            "service", "Timber Management Backend",
            "javaVersion", System.getProperty("java.version")
        );
    }
}