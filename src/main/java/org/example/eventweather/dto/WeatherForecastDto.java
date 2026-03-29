package org.example.eventweather.dto;

import org.example.eventweather.model.WeatherStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO для прогнозу погоди.
 * Використовується в REST API (/api/weather) та при вбудовуванні в EventDto.
 */
@Data
@Builder
public class WeatherForecastDto {

    private Long id;
    private String city;
    private LocalDate forecastDate;
    private Integer precipProbability;
    private Integer weatherCode;
    private Double tempAvgC;
    private Double windMaxKmh;
    private WeatherStatus status;
    private LocalDateTime fetchedAt;

    /** Людський опис погодного коду (для tooltip / деталей) */
    public String getWeatherDescription() {
        if (weatherCode == null) return "Невідомо";
        if (weatherCode == 0)              return "Ясно ☀️";
        if (weatherCode <= 3)              return "Хмарно 🌤️";
        if (weatherCode <= 48)             return "Туман 🌫️";
        if (weatherCode <= 67)             return "Дощ 🌧️";
        if (weatherCode <= 77)             return "Сніг ❄️";
        if (weatherCode <= 82)             return "Злива 🌧️";
        if (weatherCode <= 99)             return "Гроза ⛈️";
        return "Невідомо";
    }
}
