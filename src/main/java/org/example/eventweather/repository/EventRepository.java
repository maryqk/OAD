package org.example.eventweather.repository;

import org.example.eventweather.model.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {

    Optional<Event> findByExternalId(String externalId);

    boolean existsByExternalId(String externalId);

    List<Event> findByEventDateBetweenOrderByEventDateAsc(LocalDate from, LocalDate to);

    @Query("""
            SELECT e FROM Event e
            WHERE (:city IS NULL OR LOWER(e.city) LIKE LOWER(CONCAT('%', :city, '%')))
              AND (:keyword IS NULL OR LOWER(e.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                                   OR LOWER(e.description) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:eventType IS NULL OR LOWER(e.eventType) LIKE LOWER(CONCAT('%', :eventType, '%')))
              AND (:from IS NULL OR e.eventDate >= :from)
              AND (:to IS NULL OR e.eventDate <= :to)
            ORDER BY e.eventDate ASC
            """)
    List<Event> findByFilter(
            @Param("city") String city,
            @Param("keyword") String keyword,
            @Param("eventType") String eventType,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    @Query("SELECT DISTINCT e.city FROM Event e WHERE e.city IS NOT NULL ORDER BY e.city")
    List<String> findAllCities();

    @Query("SELECT DISTINCT e.eventType FROM Event e WHERE e.eventType IS NOT NULL ORDER BY e.eventType")
    List<String> findAllEventTypes();
}
