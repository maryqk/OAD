package org.example.eventweather;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties
public class EventweatherApplication {

    public static void main(String[] args) {
        SpringApplication.run(EventweatherApplication.class, args);
    }

}
