package com.rutalimpia.flota;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.rutalimpia.flota.controller.VersionController;
import java.util.Map;
import org.junit.jupiter.api.Test;

class VersionControllerTest {

    @Test
    void devuelveElCommitConElQueSeConstruyoLaImagen() {
        Map<String, String> respuesta = new VersionController("abc123").version();
        assertEquals("flota", respuesta.get("servicio"));
        assertEquals("Gestión de flota RutaLimpia", respuesta.get("descripcion"));
        assertEquals("abc123", respuesta.get("commit"));
    }
}
