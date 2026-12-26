package org.example.dongnea;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
@SpringBootApplication
public class DongNeaApplication {

    public static void main(String[] args) {
        SpringApplication.run(DongNeaApplication.class, args);
    }

}
