package org.example.eventweather.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;


@Entity
@Table(name = "weather_forecasts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"city", "forecast_date"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WeatherForecast {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 128)
    private String city;

    @Column(name = "forecast_date", nullable = false)
    private LocalDate forecastDate;

    @Column(name = "precip_probability")
    private Integer precipProbability;


    @Column(name = "weather_code")
    private Integer weatherCode;

    @Column(name = "temp_avg_c")
    private Double tempAvgC;

    @Column(name = "wind_max_kmh")
    private Double windMaxKmh;


    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private WeatherStatus status;

    @Column(name = "fetched_at", nullable = false)
    private LocalDateTime fetchedAt;
}
