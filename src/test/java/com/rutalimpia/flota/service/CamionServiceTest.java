package com.rutalimpia.flota.service;

import com.rutalimpia.flota.dto.CamionRequest;
import com.rutalimpia.flota.model.Camion;
import com.rutalimpia.flota.repository.CamionRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CamionServiceTest {

    @Mock CamionRepository repository;
    @InjectMocks CamionService service;

    @Test
    void crearCopiaCamposDelRequest() {
        when(repository.save(any(Camion.class))).thenAnswer(inv -> inv.getArgument(0));

        Camion c = service.crear(new CamionRequest("ABCD-12", 5000, 3L, true));

        assertThat(c.getPatente()).isEqualTo("ABCD-12");
        assertThat(c.getCapacidad()).isEqualTo(5000);
        assertThat(c.getConductorId()).isEqualTo(3L);
        assertThat(c.isDisponible()).isTrue();
    }

    @Test
    void cambiarDisponibilidadActualizaValor() {
        Camion existente = new Camion();
        existente.setDisponible(true);
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        when(repository.save(any(Camion.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<Camion> r = service.cambiarDisponibilidad(1L, false);

        assertThat(r).isPresent();
        assertThat(r.get().isDisponible()).isFalse();
    }

    @Test
    void cambiarDisponibilidadSinValorConservaActual() {
        Camion existente = new Camion();
        existente.setDisponible(true);
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        when(repository.save(any(Camion.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<Camion> r = service.cambiarDisponibilidad(1L, null);

        assertThat(r.get().isDisponible()).isTrue();
        ArgumentCaptor<Camion> captor = ArgumentCaptor.forClass(Camion.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().isDisponible()).isTrue();
    }

    @Test
    void reservarTrueSoloSiUnaFilaAfectada() {
        when(repository.reservar(1L)).thenReturn(1);
        when(repository.reservar(2L)).thenReturn(0);

        assertThat(service.reservar(1L)).isTrue();
        assertThat(service.reservar(2L)).isFalse();
    }

    @Test
    void cambiarDisponibilidadInexistenteDevuelveVacio() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThat(service.cambiarDisponibilidad(99L, true)).isEmpty();
    }

    @Test
    void eliminarCamionSinRetirosLoBorra() {
        Camion libre = new Camion();
        libre.setAsignados(0);
        when(repository.findById(1L)).thenReturn(Optional.of(libre));

        assertThat(service.eliminar(1L)).isEqualTo(CamionService.ResultadoEliminacion.ELIMINADO);
        verify(repository).delete(libre);
    }

    @Test
    void eliminarCamionConRetirosNoLoBorra() {
        Camion ocupado = new Camion();
        ocupado.setAsignados(1);
        when(repository.findById(2L)).thenReturn(Optional.of(ocupado));

        assertThat(service.eliminar(2L)).isEqualTo(CamionService.ResultadoEliminacion.CON_RETIROS);
        verify(repository, never()).delete(any(Camion.class));
    }

    @Test
    void eliminarCamionInexistenteDevuelveNoExiste() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThat(service.eliminar(99L)).isEqualTo(CamionService.ResultadoEliminacion.NO_EXISTE);
        verify(repository, never()).delete(any(Camion.class));
    }
}
