package org.example.eventweather.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "internetbilet")
public class InternetBiletProperties {

    private String baseUrl = "https://internet-bilet.ua";


    private List<String> cities = List.of();

    private int maxEvents = 100;
    private long requestDelayMs = 400;
    private int timeoutMs = 10000;
}