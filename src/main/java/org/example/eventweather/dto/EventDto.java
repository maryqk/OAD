package org.example.eventweather.dto;

import org.example.eventweather.model.WeatherStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;


@Data
@Builder
public class EventDto {

    private Long id;
    private String externalId;
    private String title;
    private String url;
    private LocalDate eventDate;
    private LocalTime eventTime;
    private String city;
    private String venue;
    private String eventType;
    private String imageUrl;
    private String description;
    private String priceInfo;

    private Integer precipProbability;

    private Integer weatherCode;

    private Double tempAvgC;

    private Double windMaxKmh;

    private WeatherStatus weatherStatus;


    public String getWeatherBadgeClass() {
        if (weatherStatus == null) return "badge-unknown";
        return switch (weatherStatus) {
            case GREEN   -> "badge-green";
            case YELLOW  -> "badge-yellow";
            case RED     -> "badge-red";
            default      -> "badge-unknown";
        };
    }


    public String getWeatherEmoji() {
        if (weatherStatus == null) return "⚪";
        return switch (weatherStatus) {
            case GREEN   -> "🟢";
            case YELLOW  -> "🟡";
            case RED     -> "🔴";
            default      -> "⚪";
        };
    }
}
