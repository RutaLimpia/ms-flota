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

    // En servicio y con capacidad libre.
    @GetMapping("/camiones/disponibles")
    public List<Camion> disponibles() {
        return repository.findConCapacidad();
    }

    // Interno: lo invoca la Lambda de asignación. Suma un retiro al camión.
    // 409 si está fuera de servicio, lleno o no existe.
    @PostMapping("/camiones/{id}/reservar")
    public ResponseEntity<?> reservar(@PathVariable Long id) {
        return service.reservar(id)
                ? ResponseEntity.ok(Map.of("reservado", true))
                : ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Camión no disponible o sin capacidad"));
    }

    // Interno: lo invocan Rutas (retiro cerrado) y la Lambda de asignación (asignación fallida).
    // Resta un retiro. 409 si no había ninguno que liberar.
    @PostMapping("/camiones/{id}/liberar")
    public ResponseEntity<?> liberar(@PathVariable Long id) {
        return service.liberar(id)
                ? ResponseEntity.ok(Map.of("liberado", true))
                : ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "El camión no tiene retiros que liberar"));
    }

    @PutMapping("/camiones/{id}/disponibilidad")
    public ResponseEntity<?> disponibilidad(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return service.cambiarDisponibilidad(id, body.get("disponible"))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 204 si se eliminó, 404 si no existe y 409 si tiene retiros asignados.
    @DeleteMapping("/camiones/{id}")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        return switch (service.eliminar(id)) {
            case ELIMINADO -> ResponseEntity.noContent().build();
            case NO_EXISTE -> ResponseEntity.notFound().build();
            case CON_RETIROS -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "El camión tiene retiros asignados: ciérralos antes de eliminarlo"));
        };
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> datoInvalido(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }
}
