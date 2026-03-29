package org.example.eventweather.controller;

import lombok.RequiredArgsConstructor;
import org.example.eventweather.dto.EventDto;
import org.example.eventweather.dto.EventFilterDto;
import org.example.eventweather.service.EventService;
import org.example.eventweather.service.InternetBiletScraperService;  // <-- замінено
import org.example.eventweather.service.WeatherService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;
    private final InternetBiletScraperService scraperService;
    private final WeatherService weatherService;

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("filter", new EventFilterDto());
        model.addAttribute("cities", eventService.getAllCities());
        model.addAttribute("eventTypes", eventService.getAllEventTypes());
        model.addAttribute("totalEvents", eventService.countAll());
        return "index";
    }

    @GetMapping("/events")
    public String events(@ModelAttribute EventFilterDto filter, Model model) {
        List<EventDto> events = eventService.findAll(filter);
        model.addAttribute("events", events);
        model.addAttribute("filter", filter);
        model.addAttribute("cities", eventService.getAllCities());
        model.addAttribute("eventTypes", eventService.getAllEventTypes());
        model.addAttribute("total", events.size());
        return "events";
    }

    @GetMapping("/events/{id}")
    public String eventDetail(@PathVariable Long id, Model model) {
        return eventService.findById(id)
                .map(event -> {
                    model.addAttribute("event", event);
                    return "event-detail";
                })
                .orElse("redirect:/events");
    }

    @PostMapping("/admin/scrape")
    public String triggerScrape(RedirectAttributes ra) {
        int count = scraperService.scrapeUpcomingEvents().size();
        ra.addFlashAttribute("message", "Знайдено нових івентів: " + count);
        return "redirect:/events";
    }

    @PostMapping("/admin/refresh-weather")
    public String triggerWeatherRefresh(RedirectAttributes ra) {
        eventService.getAllCities().forEach(weatherService::fetchAndSaveForCity);
        ra.addFlashAttribute("message", "Погоду оновлено для всіх міст");
        return "redirect:/events";
    }
}