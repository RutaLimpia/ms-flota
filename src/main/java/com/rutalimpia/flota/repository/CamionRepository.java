package com.rutalimpia.flota.repository;

import com.rutalimpia.flota.model.Camion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface CamionRepository extends JpaRepository<Camion, Long> {
    List<Camion> findByDisponibleTrue();

    // Atómico: devuelve 1 si el camión estaba disponible y quedó reservado, 0 si no.
    @Modifying
    @Transactional
    @Query("update Camion c set c.disponible = false where c.id = :id and c.disponible = true")
    int reservar(@Param("id") Long id);
}
