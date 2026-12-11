package com.example.voiture.model;

/**
 * DTO renvoye par l'API. Volontairement petit (quelques centaines d'octets,
 * tres en dessous de la limite de 3 a 10 Ko fixee par l'enonce) pour que la
 * latence mesuree soit celle du traitement et du transport, pas de la
 * serialisation d'un gros objet.
 */
public record Car(Long id, String marque, String modele, Long clientId) {
}
