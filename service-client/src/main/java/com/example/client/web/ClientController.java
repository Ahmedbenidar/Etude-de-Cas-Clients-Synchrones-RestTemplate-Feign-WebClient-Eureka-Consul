package com.example.client.web;

import com.example.client.feign.CarFeignClient;
import com.example.client.model.Car;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Les trois endpoints demandes par la partie A2.2 du lab.
 *
 * Chacun appelle EXACTEMENT le meme endpoint du Service Voiture, avec le meme
 * payload et les memes conditions de discovery : la seule variable est la
 * technique HTTP utilisee. C'est ce qui rend la comparaison valide.
 *
 * La reponse enveloppe le resultat dans une enveloppe de metadonnees
 * (technique, duree cote client, succes) pour alimenter les tableaux du rendu.
 */
@RestController
@RequestMapping("/api/clients")
public class ClientController {

    /** Nom logique du service cible : resolu par Eureka ou Consul selon le profil. */
    private static final String VOITURE_URL = "http://SERVICE-VOITURE/api/cars/byClient/";

    private final RestTemplate restTemplate;
    private final CarFeignClient feignClient;
    private final WebClient webClient;

    public ClientController(RestTemplate restTemplate,
                            CarFeignClient feignClient,
                            WebClient.Builder loadBalancedWebClientBuilder) {
        this.restTemplate = restTemplate;
        this.feignClient = feignClient;
        this.webClient = loadBalancedWebClientBuilder
                .baseUrl("http://SERVICE-VOITURE")
                .build();
    }

    /** Client 1 : RestTemplate (synchrone, bloquant). */
    @GetMapping("/{id}/car/rest")
    public ResponseEntity<Map<String, Object>> viaRest(@PathVariable Long id) {
        long start = System.nanoTime();
        try {
            Car[] cars = restTemplate.getForObject(VOITURE_URL + id, Car[].class);
            return build("RestTemplate", start, List.of(cars == null ? new Car[0] : cars), null);
        } catch (Exception e) {
            return build("RestTemplate", start, List.of(), e);
        }
    }

    /** Client 2 : Feign (declaratif). */
    @GetMapping("/{id}/car/feign")
    public ResponseEntity<Map<String, Object>> viaFeign(@PathVariable Long id) {
        long start = System.nanoTime();
        try {
            List<Car> cars = feignClient.byClient(id);
            return build("Feign", start, cars, null);
        } catch (Exception e) {
            return build("Feign", start, List.of(), e);
        }
    }

    /** Client 3 : WebClient utilise en mode synchrone via block(). */
    @GetMapping("/{id}/car/webclient")
    public ResponseEntity<Map<String, Object>> viaWebClient(@PathVariable Long id) {
        long start = System.nanoTime();
        try {
            List<Car> cars = webClient.get()
                    .uri("/api/cars/byClient/{id}", id)
                    .retrieve()
                    .bodyToFlux(Car.class)
                    .collectList()
                    .block();
            return build("WebClient", start, cars == null ? List.of() : cars, null);
        } catch (Exception e) {
            return build("WebClient", start, List.of(), e);
        }
    }

    private ResponseEntity<Map<String, Object>> build(String technique,
                                                      long startNanos,
                                                      List<Car> cars,
                                                      Exception error) {
        double elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0;

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("technique", technique);
        body.put("dureeClientMs", Math.round(elapsedMs * 1000) / 1000.0);
        body.put("succes", error == null);
        if (error != null) {
            body.put("erreur", error.getClass().getSimpleName() + ": " + error.getMessage());
        }
        body.put("nbVoitures", cars.size());
        body.put("voitures", cars);
        return error == null ? ResponseEntity.ok(body) : ResponseEntity.status(503).body(body);
    }
}
