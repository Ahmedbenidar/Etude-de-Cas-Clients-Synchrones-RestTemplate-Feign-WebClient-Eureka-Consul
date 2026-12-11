package com.example.client.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Les deux builders de clients HTTP sont @LoadBalanced : ils acceptent une URL
 * dont l'hote est un NOM LOGIQUE (SERVICE-VOITURE) et delegent la resolution
 * de l'instance au discovery actif (Eureka ou Consul).
 */
@Configuration
public class HttpClientsConfig {

    /** Client 1 : RestTemplate, synchrone bloquant, historique de Spring. */
    @Bean
    @LoadBalanced
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        return new RestTemplate(factory);
    }

    /**
     * Client 3 : WebClient, API reactive. Dans ce lab il est utilise en mode
     * synchrone (block()) pour une comparaison a armes egales.
     * @LoadBalanced est requis pour resoudre le nom logique.
     */
    @Bean
    @LoadBalanced
    public WebClient.Builder loadBalancedWebClientBuilder() {
        return WebClient.builder();
    }
}
