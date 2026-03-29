package org.example.eventweather.controller;

import lombok.RequiredArgsConstructor;
import org.example.eventweather.dto.EventDto;
import org.example.eventweather.dto.EventFilterDto;
import org.example.eventweather.dto.WeatherForecastDto;
import org.example.eventweather.mapper.WeatherMapper;
import org.example.eventweather.service.EventService;
import org.example.eventweather.service.WeatherService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ApiController {

    private final EventService eventService;
    private final WeatherService weatherService;
    private final WeatherMapper weatherMapper;

    @GetMapping("/events")
    public List<EventDto> getEvents(@ModelAttribute EventFilterDto filter) {
        return eventService.findAll(filter);
    }

    @GetMapping("/events/{id}")
    public ResponseEntity<EventDto> getEvent(@PathVariable Long id) {
        return eventService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/weather")
    public ResponseEntity<WeatherForecastDto> getWeather(
            @RequestParam String city,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return weatherService.getForecast(city, date)
                .map(weatherMapper::toDto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/cities")
    public List<String> getCities() {
        return eventService.getAllCities();
    }

    @GetMapping("/events/{id}/description")
    public ResponseEntity<java.util.Map<String, String>> getEventDescription(@PathVariable Long id) {
        String description = eventService.getOrFetchDescription(id);

        java.util.Map<String, String> response = new java.util.HashMap<>();
        response.put("description", description != null ? description : "");

        return ResponseEntity.ok(response);
    }
}