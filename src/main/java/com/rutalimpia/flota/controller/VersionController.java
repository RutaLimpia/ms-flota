package com.rutalimpia.flota.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Versión desplegada: el pipeline construye la imagen con el SHA del commit en GIT_SHA.
// Permite comprobar qué commit está corriendo en el Swarm tras un push.
@RestController
@RequestMapping("/v1/flota")
public class VersionController {

    private final String commit;

    public VersionController(@Value("${GIT_SHA:desconocido}") String commit) {
        this.commit = commit;
    }

    @GetMapping("/version")
    public Map<String, String> version() {
        return Map.of("servicio", "flota", "descripcion", "Gestión de flota RutaLimpia", "commit", commit);
    }
}
