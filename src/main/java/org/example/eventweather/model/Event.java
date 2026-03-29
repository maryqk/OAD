package org.example.eventweather.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Cached event scraped from karabas.com.
 * externalId — унікальний ідентифікатор, побудований з URL івенту
 * (щоб не дублювати при повторному скрейпі).
 */
@Entity
@Table(name = "events",
        uniqueConstraints = @UniqueConstraint(columnNames = "external_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, length = 512)
    private String externalId;

    @Column(nullable = false, length = 1024)
    private String title;

    @Column(nullable = false, length = 1024)
    private String url;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(name = "event_time")
    private LocalTime eventTime;

    @Column(length = 128)
    private String city;

    @Column(length = 512)
    private String venue;

    @Column(name = "event_type", length = 256)
    private String eventType;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "price_info", length = 256)
    private String priceInfo;

    @Column(name = "scraped_at", nullable = false)
    private LocalDateTime scrapedAt;
}
