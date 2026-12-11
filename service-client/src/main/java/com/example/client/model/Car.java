package com.example.client.model;

/** Meme contrat que le DTO expose par SERVICE-VOITURE. */
public record Car(Long id, String marque, String modele, Long clientId) {
}
