package com.rutalimpia.flota.model;


import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@Table(name = "camiones")
// Solo se escriben las columnas modificadas: cambiar la disponibilidad no pisa "asignados"
@DynamicUpdate
public class Camion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String patente;
    private Integer capacidad; // retiros que puede tener asignados a la vez
    private Long conductorId;
    private boolean disponible; // en servicio: lo enciende o apaga administración
    // Retiros asignados pendientes. Solo lo cambian reservar y liberar, con updates atómicos.
    // El valor por defecto en la columna deja en 0 las filas que ya existían
    @Column(nullable = false)
    @ColumnDefault("0")
    private int asignados;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPatente() { return patente; }
    public void setPatente(String patente) { this.patente = patente; }
    public Integer getCapacidad() { return capacidad; }
    public void setCapacidad(Integer capacidad) { this.capacidad = capacidad; }
    public Long getConductorId() { return conductorId; }
    public void setConductorId(Long conductorId) { this.conductorId = conductorId; }
    public boolean isDisponible() { return disponible; }
    public void setDisponible(boolean disponible) { this.disponible = disponible; }
    public int getAsignados() { return asignados; }
    public void setAsignados(int asignados) { this.asignados = asignados; }
}
