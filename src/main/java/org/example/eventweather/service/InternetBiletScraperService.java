package org.example.eventweather.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.eventweather.config.InternetBiletProperties;
import org.example.eventweather.model.Event;
import org.example.eventweather.repository.EventRepository;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InternetBiletScraperService {

    private final EventRepository eventRepo;
    private final InternetBiletProperties props;
    private final ObjectMapper objectMapper;

    private static final String EVENTS_PATH = "/uk/events/list";

    /** Типи подій за стандартом schema.org */
    private static final Set<String> EVENT_TYPES = Set.of(
            "SocialEvent", "MusicEvent", "TheaterEvent",
            "ChildrensEvent", "ComedyEvent", "DanceEvent",
            "Festival", "SportsEvent", "ScreeningEvent", "ExhibitionEvent"
    );

    private static final java.util.Map<String, String> UA_MONTHS = java.util.Map.ofEntries(
            java.util.Map.entry("січня", "01"),   java.util.Map.entry("лютого", "02"),
            java.util.Map.entry("березня", "03"), java.util.Map.entry("квітня", "04"),
            java.util.Map.entry("травня", "05"),  java.util.Map.entry("червня", "06"),
            java.util.Map.entry("липня", "07"),   java.util.Map.entry("серпня", "08"),
            java.util.Map.entry("вересня", "09"), java.util.Map.entry("жовтня", "10"),
            java.util.Map.entry("листопада", "11"), java.util.Map.entry("грудня", "12")
    );

    @Transactional
    public List<Event> scrapeUpcomingEvents() {
        List<String> baseUrls = buildBaseUrls();
        List<Event> saved = new ArrayList<>();

        outer:
        for (String baseUrl : baseUrls) {
            log.info("Scraping source: {}", baseUrl);
            int page = 1;
            while (true) {
                String url = (page == 1) ? baseUrl : baseUrl + "?page=" + page;
                log.info("  Fetching page {}: {}", page, url);
                try {
                    int newOnPage = scrapePage(url, saved);

                    // Якщо на сторінці 0 елементів — значить ми дійшли до кінця списку
                    if (newOnPage == 0) {
                        log.info("  Page {} is empty — stopping source", page);
                        break;
                    }

                    if (props.getMaxEvents() > 0 && saved.size() >= props.getMaxEvents()) {
                        log.info("  Limit reached ({} events)", props.getMaxEvents());
                        break outer;
                    }

                    page++;
                    Thread.sleep(props.getRequestDelayMs());
                } catch (Exception e) {
                    log.error("  ❌ Error on page {}: {}", page, e.getMessage());
                    break;
                }
            }
        }

        log.info("Scrape complete. Total saved: {}", saved.size());
        return saved;
    }

    private int scrapePage(String url, List<Event> saved) throws Exception {
        Document doc = connect(url).get();

        // Використовуємо більш надійний селектор зображень як якір для картки
        Elements eventImages = doc.select("img.event-list-item");
        log.info("    Found {} items on page", eventImages.size());

        if (eventImages.isEmpty()) return 0;

        for (Element img : eventImages) {
            if (props.getMaxEvents() > 0 && saved.size() >= props.getMaxEvents()) break;

            try {
                // Знаходимо найближчий батьківський <li>, що містить всю інфо про івент
                Element card = img.closest("li");
                if (card == null) continue;

                Event event = parseCard(card);
                if (event == null) continue;

                if (eventRepo.existsByExternalId(event.getExternalId())) {
                    log.debug("    Skipping existing event: {}", event.getTitle());
                    continue;
                }

                enrichWithDetails(event);
                eventRepo.save(event);
                saved.add(event);

                Thread.sleep(props.getRequestDelayMs());
            } catch (Exception e) {
                log.warn("    ⚠️ Failed to parse card: {}", e.getMessage());
            }
        }
        return eventImages.size();
    }

    private Event parseCard(Element card) {
        // Пріоритет 1: JSON-LD
        for (Element scriptEl : card.select("script[type=application/ld+json]")) {
            try {
                JsonNode root = objectMapper.readTree(scriptEl.html());
                String type = root.path("@type").asText("");
                if (EVENT_TYPES.contains(type)) {
                    Event e = parseFromJsonLd(root, card, type);
                    if (e != null) return e;
                }
            } catch (Exception ex) {
                log.debug("JSON-LD parse failed: {}", ex.getMessage());
            }
        }
        // Пріоритет 2: HTML Fallback
        return parseFromHtml(card);
    }

    private Event parseFromJsonLd(JsonNode root, Element card, String schemaType) {
        String url = root.path("url").asText(null);
        String title = root.path("name").asText(null);
        if (url == null || title == null || title.isBlank()) return null;

        LocalDate eventDate = null;
        LocalTime eventTime = null;
        String startRaw = root.path("startDate").asText(null);
        if (startRaw != null) {
            try {
                // Формат: 2024-05-20T19:00:00+03:00
                LocalDateTime ldt = LocalDateTime.parse(startRaw, DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                eventDate = ldt.toLocalDate();
                eventTime = ldt.toLocalTime();
            } catch (Exception e) {
                try { eventDate = LocalDate.parse(startRaw.substring(0, 10)); } catch (Exception ignored) {}
            }
        }

        String venue = root.path("location").path("name").asText(null);
        String city  = root.path("location").path("address").path("addressLocality").asText(null);

        // Зображення з data-original (lazy load)
        Element img = card.selectFirst("img.event-list-item");
        String imageUrl = null;
        if (img != null) {
            imageUrl = img.attr("data-original");
            if (imageUrl.isBlank()) imageUrl = img.attr("src");
            if (imageUrl != null && imageUrl.startsWith("/")) {
                imageUrl = "https://internet-bilet.ua" + imageUrl;
            }
        }

        String priceInfo = buildPriceInfo(root.path("offers"), card);
        String dataId = img != null ? img.attr("data-id") : "";
        String externalId = dataId.isBlank() ? extractExternalId(url) : dataId;

        return Event.builder()
                .externalId(externalId)
                .title(title)
                .url(url)
                .eventDate(eventDate)
                .eventTime(eventTime)
                .city(city)
                .venue(venue)
                .eventType(schemaTypeToUa(schemaType))
                .imageUrl(imageUrl)
                .priceInfo(priceInfo)
                .scrapedAt(LocalDateTime.now())
                .build();
    }

    private Event parseFromHtml(Element card) {
        Element linkEl = card.selectFirst("div.event-title a[href]");
        if (linkEl == null) return null;

        String url = linkEl.absUrl("href");
        String title = linkEl.text().trim();

        Element img = card.selectFirst("img.event-list-item");
        String imageUrl = (img != null) ? img.attr("abs:data-original") : null;
        if (imageUrl == null || imageUrl.isBlank()) imageUrl = (img != null) ? img.attr("abs:src") : null;

        LocalDate eventDate = null;
        LocalTime eventTime = null;
        Element dateEl = card.selectFirst("div.event-date");
        if (dateEl != null) {
            String[] dt = parseDateTimeText(dateEl.text().trim());
            try { if (dt[0] != null) eventDate = LocalDate.parse(dt[0]); } catch (Exception ignored) {}
            try { if (dt[1] != null) eventTime = LocalTime.parse(dt[1]); } catch (Exception ignored) {}
        }

        String city  = card.selectFirst("span.city")  != null ? card.selectFirst("span.city").text().trim()  : null;
        String venue = card.selectFirst("span.place") != null ? card.selectFirst("span.place").text().trim() : null;
        String price = card.selectFirst("span.price") != null ? card.selectFirst("span.price").text().trim() : null;
        String dataId = img != null ? img.attr("data-id") : "";

        return Event.builder()
                .externalId(dataId.isBlank() ? extractExternalId(url) : dataId)
                .title(title)
                .url(url)
                .eventDate(eventDate)
                .eventTime(eventTime)
                .city(city)
                .venue(venue)
                .imageUrl(imageUrl)
                .priceInfo(price)
                .scrapedAt(LocalDateTime.now())
                .build();
    }

    public void enrichWithDetails(Event event) {
        if (event.getUrl() == null) {
            log.warn("URL is null for event: {}", event.getTitle());
            return;
        }

        log.info("Scraping description from: {}", event.getUrl());
        try {
            Document doc = connect(event.getUrl()).get();

            Element descrEl = doc.selectFirst(".descr-unified");

            if (descrEl != null) {
                Element heading = descrEl.selectFirst("h2.event-description-heading");
                if (heading != null) heading.remove();


                descrEl.select("iframe, script, style").remove();

                String text = descrEl.text().trim();

                if (!text.isBlank()) {
                    event.setDescription(text);
                    log.info("Successfully extracted description ({} chars) for ID: {}", text.length(), event.getId());
                } else {
                    log.warn("Element .descr-unified found, but text is empty for: {}", event.getUrl());
                }
            } else {
                log.warn("Description element (.descr-unified) NOT FOUND on page: {}", event.getUrl());

                Element fallbackEl = doc.selectFirst(".event-description");
                if (fallbackEl != null) {
                    event.setDescription(fallbackEl.text().trim());
                    log.info("Extracted description using fallback selector for ID: {}", event.getId());
                }
            }
        } catch (Exception e) {
            log.error("Could not fetch details for {}: {}", event.getUrl(), e.getMessage());
        }
    }

    private List<String> buildBaseUrls() {
        List<String> cities = props.getCities();
        if (cities == null || cities.isEmpty()) {
            return List.of(props.getBaseUrl() + EVENTS_PATH);
        }
        return cities.stream()
                .filter(c -> c != null && !c.isBlank())
                .map(city -> "https://" + city.toLowerCase().trim() + ".internet-bilet.ua" + EVENTS_PATH)
                .distinct()
                .collect(Collectors.toList());
    }

    private Connection connect(String url) {
        return Jsoup.connect(url)
                .timeout(props.getTimeoutMs())
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/123.0.0.0 Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .header("Accept-Language", "uk-UA,uk;q=0.9,en-US;q=0.8,en;q=0.7")
                // ВАЖЛИВО: Видалено "br" (Brotli), бо Jsoup не вміє його декомпресувати без сторонніх ліб
                .header("Accept-Encoding", "gzip, deflate")
                .referrer("https://www.google.com")
                .followRedirects(true);
    }

    private String buildPriceInfo(JsonNode offers, Element card) {
        Element priceEl = card.selectFirst("span.price");
        if (priceEl != null && !priceEl.text().isBlank()) return priceEl.text().trim();

        if (offers != null && !offers.isMissingNode()) {
            String low  = offers.path("lowPrice").asText(null);
            String high = offers.path("highPrice").asText(null);
            String cur  = offers.path("priceCurrency").asText("UAH");
            if (low != null && !low.equals("0")) {
                if (high != null && !high.equals("0") && !high.equals(low))
                    return "від " + low + " до " + high + " " + cur;
                return "від " + low + " " + cur;
            }
        }
        return null;
    }

    private String[] parseDateTimeText(String text) {
        String[] result = {null, null};
        try {
            String[] parts = text.split(",");
            String[] dateParts = parts[0].trim().split("\\s+");
            String day = dateParts[0];
            String month = UA_MONTHS.get(dateParts[1].toLowerCase());
            if (month == null) return result;

            int year = LocalDate.now().getYear();
            LocalDate candidate = LocalDate.parse(year + "-" + month + "-" + String.format("%02d", Integer.parseInt(day)));
            if (candidate.isBefore(LocalDate.now().minusDays(1)))
                candidate = candidate.plusYears(1);

            result[0] = candidate.toString();
            if (parts.length > 1) result[1] = parts[1].trim();
        } catch (Exception ignored) {}
        return result;
    }

    private String extractExternalId(String url) {
        return url.replaceAll("https?://[^/]+/uk/(?:events/)?", "")
                .replaceAll("/$", "")
                .replace("/", "-");
    }

    private String schemaTypeToUa(String type) {
        return switch (type) {
            case "MusicEvent"     -> "Концерт";
            case "TheaterEvent"   -> "Театр";
            case "ChildrensEvent" -> "Дітям";
            case "ComedyEvent"    -> "Стендап / Гумор";
            case "DanceEvent"     -> "Танці";
            case "Festival"       -> "Фестиваль";
            case "SportsEvent"    -> "Спорт";
            case "ScreeningEvent" -> "Кіно";
            case "ExhibitionEvent"-> "Виставка";
            default               -> "Захід";
        };
    }
}