package org.example.eventweather.repository;

import org.example.eventweather.model.WeatherForecast;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface WeatherForecastRepository extends JpaRepository<WeatherForecast, Long> {

    Optional<WeatherForecast> findByCityAndForecastDate(String city, LocalDate forecastDate);

    List<WeatherForecast> findByCityAndForecastDateBetweenOrderByForecastDateAsc(
            String city, LocalDate from, LocalDate to);

    @Modifying
    @Query("DELETE FROM WeatherForecast w WHERE w.forecastDate < :date")
    void deleteOlderThan(@Param("date") LocalDate date);
}