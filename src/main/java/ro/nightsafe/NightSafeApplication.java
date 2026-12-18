package ro.nightsafe;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point of the NightSafe web application (http://localhost:8080).
 * Scheduling drives the trip monitor; async execution is used for sending e-mails.
 */
@SpringBootApplication
@EnableScheduling
@EnableAsync
public class NightSafeApplication {

    public static void main(String[] args) {
        SpringApplication.run(NightSafeApplication.class, args);
    }
}
