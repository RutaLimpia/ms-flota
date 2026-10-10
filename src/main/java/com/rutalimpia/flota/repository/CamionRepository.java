package com.rutalimpia.flota.repository;

import com.rutalimpia.flota.model.Camion;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CamionRepository extends JpaRepository<Camion, Long> {
    List<Camion> findByDisponibleTrue();
}
