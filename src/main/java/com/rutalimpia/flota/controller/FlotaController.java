package com.rutalimpia.flota.controller;

import com.rutalimpia.flota.model.Camion;
import com.rutalimpia.flota.repository.CamionRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/flota")
public class FlotaController {

    private final CamionRepository repository;

    public FlotaController(CamionRepository repository) {
        this.repository = repository;
    }

    @PostMapping("/camiones")
    public Camion crear(@RequestBody Camion camion) {
        return repository.save(camion);
    }

    @GetMapping("/camiones")
    public List<Camion> listar() {
        return repository.findAll();
    }

    @GetMapping("/camiones/disponibles")
    public List<Camion> disponibles() {
        return repository.findByDisponibleTrue();
    }

    @PutMapping("/camiones/{id}/disponibilidad")
    public ResponseEntity<?> disponibilidad(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return repository.findById(id).map(c -> {
            c.setDisponible(body.getOrDefault("disponible", c.isDisponible()));
            repository.save(c);
            return ResponseEntity.ok(c);
        }).orElse(ResponseEntity.notFound().build());
    }
}
