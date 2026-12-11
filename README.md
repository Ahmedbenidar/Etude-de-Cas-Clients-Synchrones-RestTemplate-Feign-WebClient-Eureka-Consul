# Étude de cas — Clients Synchrones : RestTemplate vs Feign vs WebClient avec Eureka et Consul

Ce dépôt contient le rendu du TP « Étude de cas : Clients Synchrones (RestTemplate vs Feign vs WebClient) avec Eureka et Consul ».

Il implémente deux microservices qui communiquent de façon **synchrone** :

- **`service-voiture`** (port `8083`) — expose l'API des voitures ;
- **`service-client`** (port `8084`) — consomme cette API avec **trois techniques HTTP différentes** ;
- **`eureka-server`** (port `8761`) — serveur de découverte utilisé en mode Eureka.

Le même code est ensuite basculé sur **Consul** (port `8500`) **sans modifier une seule ligne de Java** : seuls la dépendance Maven et le fichier de configuration changent.

---

## 1. Architecture cible

```
                     ┌──────────────────────┐
                     │  Découverte          │
                     │  Eureka :8761        │
                     │  ou Consul :8500     │
                     └──────────┬───────────┘
                                │ enregistrement / résolution du nom logique
                                │
   ┌────────────────────────┐   │   ┌──────────────────────────────┐
   │   SERVICE-CLIENT       │───┼──▶│      SERVICE-VOITURE         │
   │   :8084                │   │   │      :8083                   │
   │                        │   │   │  GET /api/cars/byClient/{id} │
   │  /car/rest  (RestTemplate) │  │                              │
   │  /car/feign (Feign)    │   │   │                              │
   │  /car/webclient (WebClient)│  │                              │
   └────────────────────────┘   │   └──────────────────────────────┘
```

Le service client n'appelle jamais une IP ni un port : il appelle **`http://SERVICE-VOITURE/...`**. C'est la découverte de services qui fournit l'adresse réelle.

---

## 2. Contenu du dépôt

| Élément | Rôle |
|---|---|
| `pom.xml` | POM parent (Spring Boot 3.2.4, Spring Cloud 2023.0.0, Java 17) avec les profils Maven `eureka` et `consul` |
| `eureka-server/` | Serveur Eureka sur le port 8761 |
| `service-voiture/` | API voitures (en mémoire) + délai artificiel de 20 ms |
| `service-client/` | Les trois implementations clientes (RestTemplate, Feign, WebClient) |
| `start_all.ps1` / `stop_all.ps1` | Démarrage et arrêt de la pile (`-Mode eureka` ou `-Mode consul`) |
| `capture_shots.ps1` | Génération des captures d'écran dans `docs/` |
| `docs/` | Captures réelles des résultats |

---

## 3. Partie A — Mise en place des microservices

### A1. Service Voiture

- Dépendances : Spring Web, Actuator, découverte de services.
- Endpoint principal : `GET /api/cars/byClient/{clientId}`.
- Base de données : **aucune**. Les données sont en mémoire, comme recommandé par l'énoncé, afin que le stockage ne pollue pas les mesures de latence.
- Le payload est volontairement petit (2 voitures, quelques centaines d'octets — très en dessous de la limite de 3 à 10 Ko).
- Un délai artificiel de **20 ms** (`Thread.sleep`) est appliqué dans l'endpoint pour rendre les différences entre clients observables.

![Endpoint direct du service voiture](docs/06-service-voiture-direct.png)

L'appel direct à `/api/cars/byClient/1` renvoie bien les deux voitures du client 1 en JSON. Le service voiture fonctionne donc correctement en isolation.

### A2. Service Client

Trois endpoints symétriques, qui appellent **exactement le même** endpoint du service voiture :

| Endpoint | Technique |
|---|---|
| `GET /api/clients/{id}/car/rest` | RestTemplate |
| `GET /api/clients/{id}/car/feign` | Feign |
| `GET /api/clients/{id}/car/webclient` | WebClient |

Chaque réponse est enveloppée dans des métadonnées (technique utilisée, durée côté client, succès) pour documenter le résultat.

---

## 4. Partie B — Les trois clients synchrones

### B1. RestTemplate

Le bean est déclaré `@LoadBalanced`, ce qui permet d'appeler directement le nom logique du service :

```java
@Bean
@LoadBalanced
public RestTemplate restTemplate() { ... }

// appel
restTemplate.getForObject("http://SERVICE-VOITURE/api/cars/byClient/" + id, Car[].class);
```

![Endpoint RestTemplate](docs/03-endpoint-rest.png)

La réponse `200 OK` contient `"technique":"RestTemplate"` et `"succes":true` avec les deux voitures. L'appel par nom logique est donc bien résolu par Eureka.

### B2. Feign

Interface déclarative, aucune URL codée en dur :

```java
@FeignClient(name = "SERVICE-VOITURE")
public interface CarFeignClient {
    @GetMapping("/api/cars/byClient/{clientId}")
    List<Car> byClient(@PathVariable("clientId") Long clientId);
}
```

![Endpoint Feign](docs/04-endpoint-feign.png)

`"technique":"Feign"` et `"succes":true`. Feign a résolu le nom logique et sérialisé automatiquement la réponse dans `List<Car>`.

### B3. WebClient

`WebClient.Builder` est injecté avec `@LoadBalanced` puis utilisé en mode synchrone via `.block()`, conformément à la consigne du TP :

```java
webClient.get()
         .uri("/api/cars/byClient/{id}", id)
         .retrieve()
         .bodyToFlux(Car.class)
         .collectList()
         .block();
```

![Endpoint WebClient](docs/05-endpoint-webclient.png)

`"technique":"WebClient"` et `"succes":true`. Le `block()` ramène bien le résultat réactif dans un flux synchrone.

**Les trois techniques renvoient donc exactement le même JSON métier** : la seule différence observable est la mécanique interne et la latence.

---

## 5. Partie C — Découverte de services

### C1. Mode Eureka

Eureka Server démarre sur le port `8761`. Les deux services s'y enregistrent sous leurs noms logiques.

![Tableau de bord Eureka](docs/01-eureka-dashboard.png)

Le tableau de bord affiche `UP_2_` : **deux instances sont enregistrées et en état UP**. Aucune instance en erreur.

![API Eureka — applications enregistrées](docs/02-eureka-apps-json.png)

L'appel à `/eureka/apps` confirme les informations exactes :

- `SERVICE-VOITURE` → `instanceId` = `SERVICE-VOITURE:8083`
- `SERVICE-CLIENT` → `instanceId` = `SERVICE-CLIENT:8084`

Chacune porte `"status":"UP"`. Les noms logiques consommés par les trois clients correspondent donc bien aux noms publiés dans le registre.

### C2. Mode Consul

Pour passer en Consul :

1. Le profil Maven `consul` remplace la dépendance Eureka par `spring-cloud-starter-consul-discovery` ;
2. Le profil Spring `consul` configure l'hôte, le port, le nom de service et le **health check Actuator**.

```bash
mvn -Pconsul clean package
java -jar service-voiture/target/service-voiture-1.0.0.jar --spring.profiles.active=consul
java -jar service-client/target/service-client-1.0.0.jar   --spring.profiles.active=consul
```

![Santé Consul — SERVICE-VOITURE](docs/07-consul-voiture-health.png)

L'API de santé Consul renvoie `"Status": "passing"` pour `SERVICE-VOITURE`. Le health check pointe sur `/actuator/health`, qui répond `UP`.

![Santé Consul — SERVICE-CLIENT](docs/08-consul-client-health.png)

`SERVICE-CLIENT` est également enregistré et `passing`. Les deux services sont donc correctement découverts par Consul.

![Catalogue Consul](docs/09-consul-catalog.png)

Le catalogue Consul liste les deux services applicatifs en plus de `consul` lui-même.

**Les trois endpoints fonctionnent à l'identique en mode Consul :**

![Consul — endpoint RestTemplate](docs/10-consul-endpoint-rest.png)

![Consul — endpoint Feign](docs/11-consul-endpoint-feign.png)

![Consul — endpoint WebClient](docs/12-consul-endpoint-webclient.png)

Les réponses sont identiques en structure et en contenu à celles du mode Eureka : `"succes":true`, deux voitures retournées, pour les trois techniques. **Aucune ligne de code Java n'a été modifiée** entre les deux modes.

---

## 6. Différence de configuration entre les deux modes

| Aspect | Eureka | Consul |
|---|---|---|
| Dépendance | `spring-cloud-starter-netflix-eureka-client` | `spring-cloud-starter-consul-discovery` |
| Serveur | `eureka-server` (Spring Boot, port 8761) | `consul agent -dev` (binaire externe, port 8500) |
| Configuration | `eureka.client.service-url.defaultZone` | `spring.cloud.consul.host/port/discovery.*` |
| Health check | TTL interne Eureka | HTTP explicite sur `/actuator/health` |
| Code Java | identique | identique |
| Interface | tableau de bord Eureka | UI Consul |

Le point important : **Spring Cloud abstrait entièrement la découverte**. `@EnableDiscoveryClient`, `@LoadBalanced`, `@FeignClient` et le nom logique `SERVICE-VOITURE` restent inchangés.

---

## 7. Comment reproduire

### Prérequis

- Java 17 ou plus
- Maven 3.9+
- Consul (uniquement pour le mode Consul)

### Mode Eureka

```bash
mvn clean package
powershell -ExecutionPolicy Bypass -File .\start_all.ps1 -Mode eureka
```

- Eureka : <http://localhost:8761>
- Voiture : <http://localhost:8083/api/cars/byClient/1>
- Client : <http://localhost:8084/api/clients/1/car/rest>

### Mode Consul

```bash
consul agent -dev -ui
mvn -Pconsul clean package
powershell -ExecutionPolicy Bypass -File .\start_all.ps1 -Mode consul
```

- Consul : <http://localhost:8500>

### Arrêt

```bash
powershell -ExecutionPolicy Bypass -File .\stop_all.ps1
```
