package com.lachozag4.pisip.infraestructura.configuracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.lachozag4.pisip.infraestructura.seguridad.JwtAccessDeniedHandler;
import com.lachozag4.pisip.infraestructura.seguridad.JwtAuthenticationEntryPoint;
import com.lachozag4.pisip.infraestructura.seguridad.JwtAuthenticationFilter;
import com.lachozag4.pisip.infraestructura.seguridad.JwtUtil;

/**
 * Reglas REALES por URL de {@link SeguridadConfig} (la prueba de roles por controlador usa una cadena simplificada).
 * Con el filtro JWT real, un token "Bearer ROL" se traduce al rol. No hay controladores: una ruta permitida llega al
 * final sin manejador (404) y una denegada se corta en la seguridad (403).
 *
 * <p>Estas reglas protegen las pantallas de cada rol: si falta un rol aqui, esa pantalla falla en silencio.
 */
@WebMvcTest(controllers = SeguridadPorRolTest.Vacio.class)
@Import({ SeguridadConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class })
class SeguridadPorRolTest {

    /** Controlador sin rutas: evita que la prueba cargue los controladores reales. */
    @org.springframework.web.bind.annotation.RestController
    static class Vacio {
    }

    private static final List<String> ROLES = List.of("ADMIN", "CAMARERO", "CAJERO", "COCINA", "BAR");
    private static final String[] TODOS = { "ADMIN", "CAMARERO", "CAJERO", "COCINA", "BAR" };

    @Autowired private MockMvc mvc;
    @MockitoBean private JwtUtil jwtUtil;

    @BeforeEach
    void tokenEsElRol() {
        // "Bearer CAJERO" => usuario "prueba" con rol CAJERO
        when(jwtUtil.isTokenValid(anyString())).thenReturn(true);
        when(jwtUtil.extractUsername(anyString())).thenReturn("prueba");
        when(jwtUtil.extractRol(anyString())).thenAnswer(i -> i.getArgument(0));
    }

    private record Ruta(HttpMethod metodo, String path, List<String> permitidos) {
    }

    private static Ruta ruta(HttpMethod metodo, String path, String... roles) {
        return new Ruta(metodo, path, List.of(roles));
    }

    private static Stream<Arguments> matriz() {
        var GET = HttpMethod.GET;
        var POST = HttpMethod.POST;
        var PUT = HttpMethod.PUT;
        var PATCH = HttpMethod.PATCH;
        var DELETE = HttpMethod.DELETE;

        List<Ruta> rutas = List.of(
                // ── Catalogo: lo leen todas las pantallas; lo edita solo el admin ──
                ruta(GET, "/api/categorias", TODOS),
                ruta(POST, "/api/categorias", "ADMIN"),
                ruta(GET, "/api/productos/activos", TODOS),
                ruta(POST, "/api/productos", "ADMIN"),
                ruta(PUT, "/api/productos/3", "ADMIN"),

                // ── Facturacion electronica: solo ADMIN y CAJERO (el camarero no cobra ni factura) ──
                ruta(POST, "/api/cuentas/1/factura", "ADMIN", "CAJERO"),
                ruta(GET, "/api/facturas", "ADMIN", "CAJERO"),
                ruta(GET, "/api/facturas/1", "ADMIN", "CAJERO"),
                ruta(GET, "/api/facturas/por-cuenta/1", "ADMIN", "CAJERO"),
                ruta(POST, "/api/facturas/1/reintentar", "ADMIN", "CAJERO"),
                ruta(GET, "/api/facturas/1/xml", "ADMIN", "CAJERO"),
                ruta(POST, "/api/facturas/1/enviar-correo", "ADMIN", "CAJERO"),
                ruta(GET, "/api/facturas/1/ride.pdf", "ADMIN", "CAJERO"),
                ruta(GET, "/api/facturas/1/lineas-nc", "ADMIN", "CAJERO"),
                ruta(POST, "/api/facturas/1/nota-credito", "ADMIN", "CAJERO"),
                ruta(GET, "/api/facturas/1/notas-credito", "ADMIN", "CAJERO"),
                ruta(GET, "/api/notas-credito", "ADMIN", "CAJERO"),
                ruta(GET, "/api/notas-credito/1", "ADMIN", "CAJERO"),
                ruta(POST, "/api/notas-credito/1/reintentar", "ADMIN", "CAJERO"),
                ruta(POST, "/api/notas-credito/1/enviar-correo", "ADMIN", "CAJERO"),
                ruta(GET, "/api/notas-credito/1/xml", "ADMIN", "CAJERO"),
                ruta(GET, "/api/notas-credito/1/ride.pdf", "ADMIN", "CAJERO"),

                // ── Firma electronica y correo de la facturacion: solo ADMIN ──
                ruta(GET, "/api/configuracion/firma", "ADMIN"),
                ruta(POST, "/api/configuracion/firma", "ADMIN"),
                ruta(DELETE, "/api/configuracion/firma", "ADMIN"),
                ruta(GET, "/api/configuracion/correo", "ADMIN"),
                ruta(PUT, "/api/configuracion/correo", "ADMIN"),
                ruta(DELETE, "/api/configuracion/correo", "ADMIN"),
                ruta(POST, "/api/configuracion/correo/probar", "ADMIN"),

                // ── Ajustes del negocio: los lee cualquiera, los edita solo el admin ──
                ruta(GET, "/api/negocio", TODOS),
                ruta(PUT, "/api/negocio", "ADMIN"),

                // ── Mesas y comedores: el mapa de mesas del camarero y del cajero los necesita ──
                ruta(GET, "/api/mesas", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(PUT, "/api/mesas/2", "ADMIN"),
                ruta(GET, "/api/comedores/activos", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(POST, "/api/comedores", "ADMIN"),
                ruta(PUT, "/api/comedores/1", "ADMIN"),

                // ── Clientes: se crean en sala o en caja ──
                ruta(GET, "/api/clientes", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(POST, "/api/clientes", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(PUT, "/api/clientes/4", "ADMIN"),

                // ── Pedidos: cocina y barra leen la produccion y marcan lo suyo ──
                ruta(GET, "/api/pedidos", TODOS),
                ruta(GET, "/api/pedidos/produccion/BAR", TODOS),
                ruta(GET, "/api/pedidos/produccion/COCINA", TODOS),
                ruta(POST, "/api/pedidos", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(PATCH, "/api/pedidos/5/listo", TODOS),
                ruta(PATCH, "/api/pedidos/5/devolver", TODOS),
                ruta(PATCH, "/api/pedidos/5/cancelar", TODOS),
                ruta(DELETE, "/api/pedidos/5", "ADMIN"),

                // ── Cuentas y cobro: cocina y barra no entran ──
                ruta(GET, "/api/cuentas/abiertas", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(POST, "/api/cuentas", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(POST, "/api/cuentas/9/pagos", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(GET, "/api/cuentas/9/pagos/items-pendientes", "ADMIN", "CAMARERO", "CAJERO"),
                ruta(PATCH, "/api/cuentas/9/estado", "ADMIN", "CAJERO"),

                // ── Caja y venta directa de piscina: cajero y admin ──
                ruta(GET, "/api/caja/actual", "ADMIN", "CAJERO"),
                ruta(POST, "/api/caja/abrir", "ADMIN", "CAJERO"),
                ruta(POST, "/api/ventas/directa", "ADMIN", "CAJERO"),

                // ── Administracion ──
                ruta(GET, "/api/reportes/ventas-dia", "ADMIN"),
                ruta(GET, "/api/usuarios", "ADMIN"));

        return rutas.stream().flatMap(r -> ROLES.stream().map(rol -> Arguments.of(r, rol)));
    }

    @ParameterizedTest(name = "{1} en {0}")
    @MethodSource("matriz")
    void cadaRolSoloEntraDondeLeCorresponde(Ruta ruta, String rol) throws Exception {
        int estado = mvc.perform(request(ruta.metodo(), ruta.path())
                        .header("Authorization", "Bearer " + rol))
                .andReturn().getResponse().getStatus();
        boolean denegado = estado == 403;

        assertThat(denegado)
                .as("%s %s con rol %s (estado %d): %s", ruta.metodo(), ruta.path(), rol, estado,
                        ruta.permitidos().contains(rol) ? "debia entrar" : "debia denegarse")
                .isEqualTo(!ruta.permitidos().contains(rol));
    }

    @ParameterizedTest(name = "sin token en {0}")
    @MethodSource("rutasPrivadas")
    void sinTokenSeRechaza(String path) throws Exception {
        int estado = mvc.perform(request(HttpMethod.GET, path)).andReturn().getResponse().getStatus();

        assertThat(estado).isEqualTo(401);
    }

    private static Stream<String> rutasPrivadas() {
        return Stream.of("/api/pedidos", "/api/cuentas/abiertas", "/api/productos/activos", "/api/caja/actual",
                "/api/reportes/ventas-dia");
    }
}
