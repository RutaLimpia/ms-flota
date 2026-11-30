package com.rutalimpia.flota.service;

import com.rutalimpia.flota.dto.CamionRequest;
import com.rutalimpia.flota.model.Camion;
import com.rutalimpia.flota.repository.CamionRepository;

import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CamionService {

    private final CamionRepository repository;

    public CamionService(CamionRepository repository) {
        this.repository = repository;
    }

    public Camion crear(CamionRequest request) {
        Camion camion = new Camion();
        camion.setPatente(request.patente());
        camion.setCapacidad(request.capacidad());
        camion.setConductorId(request.conductorId());
        camion.setDisponible(request.disponible());
        return repository.save(camion);
    }

    // true si el camión estaba disponible y quedó reservado (reserva atómica en BD).
    public boolean reservar(Long id) {
        return repository.reservar(id) == 1;
    }

    // Si no llega el campo "disponible", se conserva el valor actual.
    public Optional<Camion> cambiarDisponibilidad(Long id, Boolean disponible) {
        return repository.findById(id).map(c -> {
            if (disponible != null) {
                c.setDisponible(disponible);
            }
            return repository.save(c);
        });
    }
}
