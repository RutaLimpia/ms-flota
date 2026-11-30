package com.rutalimpia.flota.controller;

import com.rutalimpia.flota.dto.CamionRequest;
import com.rutalimpia.flota.model.Camion;
import com.rutalimpia.flota.repository.CamionRepository;
import com.rutalimpia.flota.service.CamionService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/flota")
public class FlotaController {

    private final CamionRepository repository;
    private final CamionService service;

    public FlotaController(CamionRepository repository, CamionService service) {
        this.repository = repository;
        this.service = service;
    }

    @PostMapping("/camiones")
    public Camion crear(@RequestBody CamionRequest request) {
        return service.crear(request);
    }

    @GetMapping("/camiones")
    public List<Camion> listar() {
        return repository.findAll();
    }

    @GetMapping("/camiones/disponibles")
    public List<Camion> disponibles() {
        return repository.findByDisponibleTrue();
    }

    // Interno: lo invoca la Lambda de asignación. 409 si el camión ya no está disponible.
    @PostMapping("/camiones/{id}/reservar")
    public ResponseEntity<?> reservar(@PathVariable Long id) {
        return service.reservar(id)
                ? ResponseEntity.ok(Map.of("reservado", true))
                : ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Camión no disponible"));
    }

    @PutMapping("/camiones/{id}/disponibilidad")
    public ResponseEntity<?> disponibilidad(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return service.cambiarDisponibilidad(id, body.get("disponible"))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
