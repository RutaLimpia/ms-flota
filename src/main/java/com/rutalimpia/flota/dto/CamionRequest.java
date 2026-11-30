package com.rutalimpia.flota.dto;

// Solo campos que puede enviar el cliente. El id lo asigna la BD.
public record CamionRequest(
        String patente,
        Integer capacidad,
        Long conductorId,
        boolean disponible
) {}
