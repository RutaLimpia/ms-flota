package com.rutalimpia.flota;

import com.rutalimpia.flota.model.Camion;
import com.rutalimpia.flota.repository.CamionRepository;
import com.rutalimpia.flota.service.CamionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Modelo de capacidad de punta a punta: HTTP, servicio y consultas reales sobre H2 en memoria.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:capacidad;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureMockMvc
class CapacidadTest {

    @Autowired MockMvc mvc;
    @Autowired CamionRepository repository;
    @Autowired CamionService service;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void vaciar() {
        repository.deleteAll();
    }

    private Long camion(int capacidad, boolean disponible) {
        Camion c = new Camion();
        c.setPatente("RL-TEST");
        c.setCapacidad(capacidad);
        c.setConductorId(2L);
        c.setDisponible(disponible);
        return repository.save(c).getId();
    }

    private ResultActions reservar(Long id) throws Exception {
        return mvc.perform(post("/v1/flota/camiones/{id}/reservar", id));
    }

    private ResultActions liberar(Long id) throws Exception {
        return mvc.perform(post("/v1/flota/camiones/{id}/liberar", id));
    }

    private int asignados(Long id) {
        return repository.findById(id).orElseThrow().getAsignados();
    }

    @Test
    void reservaHastaLaCapacidadYLaSiguienteDa409() throws Exception {
        Long id = camion(2, true);

        reservar(id).andExpect(status().isOk());
        reservar(id).andExpect(status().isOk());
        reservar(id).andExpect(status().isConflict());

        assertThat(asignados(id)).isEqualTo(2);
        assertThat(repository.findById(id).orElseThrow().isDisponible()).isTrue();
    }

    @Test
    void camionFueraDeServicioNoSeReserva() throws Exception {
        Long id = camion(2, false);

        reservar(id).andExpect(status().isConflict());

        assertThat(asignados(id)).isZero();
    }

    @Test
    void liberarDevuelveCapacidad() throws Exception {
        Long id = camion(1, true);
        reservar(id).andExpect(status().isOk());
        reservar(id).andExpect(status().isConflict());

        liberar(id).andExpect(status().isOk());

        assertThat(asignados(id)).isZero();
        reservar(id).andExpect(status().isOk());
    }

    @Test
    void liberarSinAsignadosDa409YNoQuedaNegativo() throws Exception {
        Long id = camion(2, true);

        liberar(id).andExpect(status().isConflict());
        liberar(999L).andExpect(status().isConflict());

        assertThat(asignados(id)).isZero();
    }

    @Test
    void camionFueraDeServicioIgualPuedeLiberar() throws Exception {
        Long id = camion(2, true);
        reservar(id).andExpect(status().isOk());
        service.cambiarDisponibilidad(id, false);

        liberar(id).andExpect(status().isOk());

        assertThat(asignados(id)).isZero();
    }

    @Test
    void disponiblesExcluyeLlenosYFueraDeServicio() throws Exception {
        Long libre = camion(2, true);
        Long lleno = camion(1, true);
        camion(5, false);
        reservar(lleno).andExpect(status().isOk());
        reservar(libre).andExpect(status().isOk());

        mvc.perform(get("/v1/flota/camiones/disponibles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(libre))
                .andExpect(jsonPath("$[0].asignados").value(1));
    }

    @Test
    void cambiarDisponibilidadConservaLosAsignados() throws Exception {
        Long id = camion(3, true);
        reservar(id).andExpect(status().isOk());

        mvc.perform(put("/v1/flota/camiones/{id}/disponibilidad", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"disponible\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.asignados").value(1));

        assertThat(asignados(id)).isEqualTo(1);
    }

    @Test
    void crearIgnoraAsignadosDelCliente() throws Exception {
        mvc.perform(post("/v1/flota/camiones").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patente\":\"RL-1\",\"capacidad\":2,\"conductorId\":2,"
                                + "\"disponible\":true,\"asignados\":9}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.asignados").value(0));
    }

    @Test
    void crearSinCapacidadPositivaDa400() throws Exception {
        for (String capacidad : new String[] {"", "\"capacidad\":0,", "\"capacidad\":-1,", "\"capacidad\":null,"}) {
            mvc.perform(post("/v1/flota/camiones").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"patente\":\"RL-1\"," + capacidad + "\"disponible\":true}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").exists());
        }
        assertThat(repository.count()).isZero();
    }

    // Las filas que existían antes de agregar la columna deben quedar en 0, nunca en NULL.
    @Test
    void laColumnaAsignadosTomaCeroPorDefecto() {
        jdbc.update("insert into camiones (patente, capacidad, conductor_id, disponible) "
                + "values ('ANTIGUO', 10, 2, true)");

        assertThat(jdbc.queryForObject(
                "select asignados from camiones where patente = 'ANTIGUO'", Integer.class)).isZero();
    }
}
