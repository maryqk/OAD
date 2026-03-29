package org.example.eventweather.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.eventweather.config.WeatherProperties;
import org.example.eventweather.model.WeatherForecast;
import org.example.eventweather.model.WeatherStatus;
import org.example.eventweather.repository.WeatherForecastRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherService {

    private final WeatherForecastRepository weatherRepo;
    private final WeatherProperties props;
    private final ObjectMapper objectMapper;

    private static final java.util.Map<String, double[]> CITY_COORDS = java.util.Map.of(
            "київ",    new double[]{50.4501, 30.5234},
            "харків",  new double[]{49.9935, 36.2304},
            "дніпро",  new double[]{48.4647, 35.0462},
            "одеса",   new double[]{46.4825, 30.7233},
            "львів",   new double[]{49.8397, 24.0297},
            "запоріжжя", new double[]{47.8388, 35.1396}
    );

    public Optional<WeatherForecast> getForecast(String city, LocalDate date) {
        return weatherRepo.findByCityAndForecastDate(city, date);
    }

    @Transactional
    public List<WeatherForecast> fetchAndSaveForCity(String city) {
        double[] coords = resolveCoords(city);
        String url = buildUrl(coords[0], coords[1]);

        log.debug("Fetching weather for {} → {}", city, url);

        try {
            String json = httpGet(url);
            List<WeatherForecast> forecasts = parseForecasts(json, city);
            forecasts.forEach(f -> saveOrUpdate(f, city));
            return forecasts;
        } catch (Exception e) {
            log.error("Failed to fetch weather for city={}: {}", city, e.getMessage());
            return List.of();
        }
    }


    private double[] resolveCoords(String city) {
        if (city == null) return new double[]{props.getApi().getLatitude(), props.getApi().getLongitude()};
        return CITY_COORDS.getOrDefault(city.toLowerCase(),
                new double[]{props.getApi().getLatitude(), props.getApi().getLongitude()});
    }

    private String buildUrl(double lat, double lon) {
        return props.getApi().getBaseUrl()
                + "?latitude=" + lat
                + "&longitude=" + lon
                + "&hourly=" + props.getApi().getHourlyVariables()
                + "&forecast_days=" + props.getApi().getForecastDays()
                + "&timezone=Europe%2FKyiv";
    }

    private String httpGet(String url) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    private List<WeatherForecast> parseForecasts(String json, String city) throws Exception {
        JsonNode root = objectMapper.readTree(json);
        JsonNode hourly = root.path("hourly");

        List<String> times        = toStringList(hourly.path("time"));
        List<Integer> precipProbs = toIntList(hourly.path("precipitation_probability"));
        List<Integer> codes       = toIntList(hourly.path("weathercode"));
        List<Double>  temps       = toDoubleList(hourly.path("temperature_2m"));
        List<Double>  winds       = toDoubleList(hourly.path("windspeed_10m"));

        // агрегуємо по днях
        java.util.Map<LocalDate, List<Integer>> precipByDay = new java.util.LinkedHashMap<>();
        java.util.Map<LocalDate, List<Integer>> codeByDay   = new java.util.LinkedHashMap<>();
        java.util.Map<LocalDate, List<Double>>  tempByDay   = new java.util.LinkedHashMap<>();
        java.util.Map<LocalDate, List<Double>>  windByDay   = new java.util.LinkedHashMap<>();

        for (int i = 0; i < times.size(); i++) {
            LocalDate date = LocalDate.parse(times.get(i).substring(0, 10));
            precipByDay.computeIfAbsent(date, d -> new ArrayList<>()).add(safeInt(precipProbs, i));
            codeByDay  .computeIfAbsent(date, d -> new ArrayList<>()).add(safeInt(codes, i));
            tempByDay  .computeIfAbsent(date, d -> new ArrayList<>()).add(safeDouble(temps, i));
            windByDay  .computeIfAbsent(date, d -> new ArrayList<>()).add(safeDouble(winds, i));
        }

        List<WeatherForecast> result = new ArrayList<>();
        for (LocalDate date : precipByDay.keySet()) {
            int maxPrecip = precipByDay.get(date).stream().mapToInt(Integer::intValue).max().orElse(0);
            int maxCode   = codeByDay  .get(date).stream().mapToInt(Integer::intValue).max().orElse(0);
            double avgTemp = tempByDay .get(date).stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double maxWind = windByDay .get(date).stream().mapToDouble(Double::doubleValue).max().orElse(0);

            result.add(WeatherForecast.builder()
                    .city(city)
                    .forecastDate(date)
                    .precipProbability(maxPrecip)
                    .weatherCode(maxCode)
                    .tempAvgC(Math.round(avgTemp * 10.0) / 10.0)
                    .windMaxKmh(Math.round(maxWind * 10.0) / 10.0)
                    .status(calcStatus(maxPrecip, maxCode))
                    .fetchedAt(LocalDateTime.now())
                    .build());
        }
        return result;
    }

    private void saveOrUpdate(WeatherForecast forecast, String city) {
        weatherRepo.findByCityAndForecastDate(city, forecast.getForecastDate())
                .ifPresentOrElse(existing -> {
                    existing.setPrecipProbability(forecast.getPrecipProbability());
                    existing.setWeatherCode(forecast.getWeatherCode());
                    existing.setTempAvgC(forecast.getTempAvgC());
                    existing.setWindMaxKmh(forecast.getWindMaxKmh());
                    existing.setStatus(forecast.getStatus());
                    existing.setFetchedAt(forecast.getFetchedAt());
                    weatherRepo.save(existing);
                }, () -> weatherRepo.save(forecast));
    }

    private WeatherStatus calcStatus(int precipProb, int weatherCode) {
        boolean isStorm = weatherCode >= 80;
        if (isStorm || precipProb >= props.getThreshold().getYellow()) return WeatherStatus.RED;
        if (precipProb >= props.getThreshold().getGreen())             return WeatherStatus.YELLOW;
        return WeatherStatus.GREEN;
    }

    private List<String> toStringList(JsonNode node) {
        List<String> list = new ArrayList<>();
        node.forEach(n -> list.add(n.asText()));
        return list;
    }

    private List<Integer> toIntList(JsonNode node) {
        List<Integer> list = new ArrayList<>();
        node.forEach(n -> list.add(n.isNull() ? 0 : n.asInt()));
        return list;
    }

    private List<Double> toDoubleList(JsonNode node) {
        List<Double> list = new ArrayList<>();
        node.forEach(n -> list.add(n.isNull() ? 0.0 : n.asDouble()));
        return list;
    }

    private int safeInt(List<Integer> list, int i) {
        return i < list.size() ? list.get(i) : 0;
    }

    private double safeDouble(List<Double> list, int i) {
        return i < list.size() ? list.get(i) : 0.0;
    }
}