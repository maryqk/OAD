package org.example.eventweather.mapper;


import org.example.eventweather.dto.EventDto;
import org.example.eventweather.model.Event;
import org.example.eventweather.model.WeatherForecast;
import org.example.eventweather.model.WeatherStatus;
import org.springframework.stereotype.Component;

@Component
public class EventMapper {

    public EventDto toDto(Event event) {
        return toDto(event, null);
    }

    public EventDto toDto(Event event, WeatherForecast weather) {
        EventDto.EventDtoBuilder builder = EventDto.builder()
                .id(event.getId())
                .externalId(event.getExternalId())
                .title(event.getTitle())
                .url(event.getUrl())
                .eventDate(event.getEventDate())
                .eventTime(event.getEventTime())
                .city(event.getCity())
                .venue(event.getVenue())
                .eventType(event.getEventType())
                .imageUrl(event.getImageUrl())
                .description(event.getDescription())
                .priceInfo(event.getPriceInfo());

        if (weather != null) {
            builder
                    .precipProbability(weather.getPrecipProbability())
                    .weatherCode(weather.getWeatherCode())
                    .tempAvgC(weather.getTempAvgC())
                    .windMaxKmh(weather.getWindMaxKmh())
                    .weatherStatus(weather.getStatus());
        } else {
            builder.weatherStatus(WeatherStatus.UNKNOWN);
        }

        return builder.build();
    }
}
