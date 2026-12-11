package com.example.client.feign;

import com.example.client.model.Car;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Client 2 : Feign declaratif.
 *
 * L'hote "SERVICE-VOITURE" est un nom logique : Feign + Spring Cloud LoadBalancer
 * resolvent l'adresse via le discovery actif. Aucun port ni IP n'apparait ici.
 */
@FeignClient(name = "SERVICE-VOITURE")
public interface CarFeignClient {

    @GetMapping("/api/cars/byClient/{clientId}")
    List<Car> byClient(@PathVariable("clientId") Long clientId);
}
