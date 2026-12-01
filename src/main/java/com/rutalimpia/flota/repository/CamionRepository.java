package com.rutalimpia.flota.repository;

import com.rutalimpia.flota.model.Camion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface CamionRepository extends JpaRepository<Camion, Long> {

    // En servicio y con espacio para al menos un retiro más.
    @Query("select c from Camion c where c.disponible = true and c.asignados < c.capacidad")
    List<Camion> findConCapacidad();

    // Atómico: suma un retiro solo si el camión está en servicio y le queda capacidad.
    // Devuelve 1 si reservó y 0 si no. La condición se evalúa dentro del mismo UPDATE,
    // así dos procesos no pueden superar la capacidad.
    @Modifying
    @Transactional
    @Query("update Camion c set c.asignados = c.asignados + 1 "
            + "where c.id = :id and c.disponible = true and c.asignados < c.capacidad")
    int reservar(@Param("id") Long id);

    // Atómico: resta un retiro si había alguno. Devuelve 1 si liberó y 0 si no.
    // No exige "disponible": un camión fuera de servicio igual cierra sus retiros.
    @Modifying
    @Transactional
    @Query("update Camion c set c.asignados = c.asignados - 1 where c.id = :id and c.asignados > 0")
    int liberar(@Param("id") Long id);
}
