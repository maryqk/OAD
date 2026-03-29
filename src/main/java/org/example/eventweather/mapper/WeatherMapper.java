package org.example.eventweather.mapper;

import org.example.eventweather.dto.WeatherForecastDto;
import org.example.eventweather.model.WeatherForecast;
import org.springframework.stereotype.Component;


@Component
public class WeatherMapper {
    public WeatherForecastDto toDto(WeatherForecast forecast) {
        return WeatherForecastDto.builder()
                .id(forecast.getId())
                .city(forecast.getCity())
                .forecastDate(forecast.getForecastDate())
                .precipProbability(forecast.getPrecipProbability())
                .weatherCode(forecast.getWeatherCode())
                .tempAvgC(forecast.getTempAvgC())
                .windMaxKmh(forecast.getWindMaxKmh())
                .status(forecast.getStatus())
                .fetchedAt(forecast.getFetchedAt())
                .build();
    }
}
