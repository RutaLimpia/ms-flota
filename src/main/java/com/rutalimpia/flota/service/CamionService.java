package com.rutalimpia.flota.service;

import com.rutalimpia.flota.dto.CamionRequest;
import com.rutalimpia.flota.model.Camion;
import com.rutalimpia.flota.repository.CamionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class CamionService {

    private final CamionRepository repository;

    public CamionService(CamionRepository repository) {
        this.repository = repository;
    }

    // Lanza IllegalArgumentException si la capacidad falta o no es positiva.
    // "asignados" no viene en el request: todo camión nuevo parte en 0.
    public Camion crear(CamionRequest request) {
        if (request.capacidad() == null || request.capacidad() <= 0) {
            throw new IllegalArgumentException("La capacidad es obligatoria y debe ser mayor que 0");
        }
        Camion camion = new Camion();
        camion.setPatente(request.patente());
        camion.setCapacidad(request.capacidad());
        camion.setConductorId(request.conductorId());
        camion.setDisponible(request.disponible());
        return repository.save(camion);
    }

    // true si se sumó un retiro al camión (reserva atómica en BD).
    public boolean reservar(Long id) {
        return repository.reservar(id) == 1;
    }

    // true si se restó un retiro; false si no había ninguno que liberar.
    public boolean liberar(Long id) {
        return repository.liberar(id) == 1;
    }

    // Pone el camión en servicio o lo saca. Si no llega el campo "disponible", se conserva.
    // En una transacción: se guarda solo esa columna, sin tocar "asignados".
    @Transactional
    public Optional<Camion> cambiarDisponibilidad(Long id, Boolean disponible) {
        return repository.findById(id).map(c -> {
            if (disponible != null) {
                c.setDisponible(disponible);
            }
            return repository.save(c);
        });
    }
}
