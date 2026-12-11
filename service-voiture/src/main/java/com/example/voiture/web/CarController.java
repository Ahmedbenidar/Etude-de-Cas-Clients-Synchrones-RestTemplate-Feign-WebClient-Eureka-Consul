package com.example.voiture.web;

import com.example.voiture.model.Car;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * API minimale exigee par la partie A du lab.
 *
 * Le delai artificiel (20 ms par defaut) rend les differences entre
 * RestTemplate, Feign et WebClient observables : sans lui, la latence locale
 * est trop faible pour distinguer les trois clients.
 */
@RestController
@RequestMapping("/api/cars")
public class CarController {

    private final List<Car> cars = List.of(
            new Car(10L, "Toyota", "Yaris", 1L),
            new Car(11L, "Dacia", "Duster", 1L),
            new Car(20L, "Renault", "Clio", 2L),
            new Car(30L, "Peugeot", "208", 3L)
    );

    @Value("${app.delay-ms:20}")
    private long delayMs;

    @GetMapping("/byClient/{clientId}")
    public ResponseEntity<List<Car>> byClient(@PathVariable Long clientId) throws InterruptedException {
        if (delayMs > 0) {
            Thread.sleep(delayMs);
        }
        List<Car> result = cars.stream()
                .filter(c -> c.clientId().equals(clientId))
                .toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Car> byId(@PathVariable Long id) {
        return cars.stream()
                .filter(c -> c.id().equals(id))
                .findFirst()
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** Expose le delai courant : utile pour prouver la configuration pendant les tests. */
    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of("delayMs", delayMs, "totalCars", cars.size());
    }
}
