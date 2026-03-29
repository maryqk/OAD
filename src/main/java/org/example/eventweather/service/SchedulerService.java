package org.example.eventweather.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.eventweather.repository.EventRepository;
import org.example.eventweather.repository.WeatherForecastRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SchedulerService {

    private final InternetBiletScraperService scraperService;   // <-- замінено
    private final WeatherService weatherService;
    private final EventRepository eventRepo;
    private final WeatherForecastRepository weatherRepo;

    @Scheduled(cron = "${scraper.cron}")
    public void scrapeEvents() {
        log.info("Scheduled scrape started");
        scraperService.scrapeUpcomingEvents();
    }

    @Scheduled(cron = "${weather.refresh.cron}")
    @Transactional
    public void refreshWeather() {
        log.info("Scheduled weather refresh started");
        List<String> cities = eventRepo.findAllCities();
        cities.forEach(weatherService::fetchAndSaveForCity);

        weatherRepo.deleteOlderThan(LocalDate.now().minusDays(1));
    }
}