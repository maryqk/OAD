package org.example.eventweather.service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.eventweather.dto.EventDto;
import org.example.eventweather.dto.EventFilterDto;
import org.example.eventweather.mapper.EventMapper;
import org.example.eventweather.model.Event;
import org.example.eventweather.model.WeatherForecast;
import org.example.eventweather.model.WeatherStatus;
import org.example.eventweather.repository.EventRepository;
import org.example.eventweather.repository.WeatherForecastRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepo;
    private final WeatherForecastRepository weatherRepo;
    private final EventMapper eventMapper;

    // ДОДАНО ЗАЛЕЖНІСТЬ для лінивого завантаження деталей
    private final InternetBiletScraperService scraperService;

    public List<EventDto> findAll(EventFilterDto filter) {
        List<Event> events = eventRepo.findByFilter(
                nullIfBlank(filter.getCity()),
                nullIfBlank(filter.getKeyword()),
                nullIfBlank(filter.getEventType()),
                filter.getFrom(),
                filter.getTo()
        );

        List<EventDto> dtos = events.stream()
                .map(e -> {
                    Optional<WeatherForecast> weather = e.getCity() != null && e.getEventDate() != null
                            ? weatherRepo.findByCityAndForecastDate(e.getCity(), e.getEventDate())
                            : Optional.empty();
                    return eventMapper.toDto(e, weather.orElse(null));
                })
                .toList();

        String statusFilter = filter.getWeatherStatus();
        if (statusFilter != null && !statusFilter.isBlank()) {
            try {
                WeatherStatus ws = WeatherStatus.valueOf(statusFilter.toUpperCase());
                return dtos.stream().filter(d -> ws.equals(d.getWeatherStatus())).toList();
            } catch (IllegalArgumentException ignored) {}
        }

        return dtos;
    }

    @Transactional
    public String getOrFetchDescription(Long id) {
        return eventRepo.findById(id).map(event -> {
            String currentDesc = event.getDescription();

            if (currentDesc == null || currentDesc.isBlank()) {
                log.info("Fetching description from source for event ID: {}", id);
                scraperService.enrichWithDetails(event);

                eventRepo.save(event);
                currentDesc = event.getDescription();
            }

            return currentDesc;
        }).orElse(null);
    }

    public Optional<EventDto> findById(Long id) {
        return eventRepo.findById(id).map(e -> {
            if (e.getDescription() == null || e.getDescription().isBlank()) {
                log.info("Enriching event details for event ID: {}", id);
                scraperService.enrichWithDetails(e);
                eventRepo.save(e);
            }

            Optional<WeatherForecast> weather = e.getCity() != null && e.getEventDate() != null
                    ? weatherRepo.findByCityAndForecastDate(e.getCity(), e.getEventDate())
                    : Optional.empty();
            return eventMapper.toDto(e, weather.orElse(null));
        });
    }

    public List<String> getAllCities() {
        return eventRepo.findAllCities();
    }

    public List<String> getAllEventTypes() {
        return eventRepo.findAllEventTypes();
    }

    public long countAll() {
        return eventRepo.count();
    }

    public List<EventDto> findByDateRange(LocalDate from, LocalDate to) {
        return eventRepo.findByEventDateBetweenOrderByEventDateAsc(from, to).stream()
                .map(e -> {
                    Optional<WeatherForecast> weather = e.getCity() != null
                            ? weatherRepo.findByCityAndForecastDate(e.getCity(), e.getEventDate())
                            : Optional.empty();
                    return eventMapper.toDto(e, weather.orElse(null));
                })
                .toList();
    }

    private String nullIfBlank(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}