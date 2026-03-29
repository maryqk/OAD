package org.example.eventweather.config;


import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "weather")
public class WeatherProperties {

    private Api api = new Api();
    private Cache cache = new Cache();
    private Threshold threshold = new Threshold();

    @Data
    public static class Api {
        private String baseUrl = "https://api.open-meteo.com/v1/forecast";
        private int forecastDays = 16;
        private double latitude = 50.4501;
        private double longitude = 30.5234;
        private String hourlyVariables =
                "temperature_2m,precipitation_probability,precipitation,weathercode,windspeed_10m";
    }

    @Data
    public static class Cache {
        private int ttlMinutes = 60;
    }

    @Data
    public static class Threshold {
        private int green = 20;
        private int yellow = 50;
    }
}
