package com.choza.consumochoza.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.choza.consumochoza.controlador.AuthControlador;
import com.choza.consumochoza.service.INegocioService;
import com.choza.consumochoza.service.IUsuarioService;

/**
 * Matriz de permisos de la web: para cada ruta y cada rol se comprueba si entra o recibe "acceso denegado".
 * No hay controladores cargados: una ruta permitida llega al final sin manejador (404) y una denegada se corta en
 * la seguridad (403), asi que solo se prueba la regla de autorizacion de {@link SecurityConfig}.
 */
@WebMvcTest(controllers = AuthControlador.class)
@Import(SecurityConfig.class)
class SeguridadPorRolTest {

    private static final List<String> ROLES = List.of("ADMIN", "CAMARERO", "CAJERO", "COCINA", "BAR");

    @Autowired private MockMvc mvc;
    @MockitoBean private ApiAuthenticationProvider apiAuthenticationProvider;
    @MockitoBean private IUsuarioService usuarioService;
    @MockitoBean private INegocioService negocioService;

    private record Ruta(HttpMethod metodo, String path, List<String> permitidos) {
    }

    private static Ruta rutaGet(String path, String... roles) {
        return new Ruta(HttpMethod.GET, path, List.of(roles));
    }

    private static Ruta rutaPost(String path, String... roles) {
        return new Ruta(HttpMethod.POST, path, List.of(roles));
    }

    /** Lo que dice la politica de negocio para cada ruta (quien puede entrar). */
    private static Stream<Arguments> matriz() {
        List<Ruta> rutas = List.of(
                // ── Cocina y barra ──
                rutaGet("/cocina", "COCINA", "ADMIN"),
                rutaGet("/api/pos/cocina/ordenes", "COCINA", "ADMIN"),
                rutaGet("/bar", "BAR", "ADMIN"),
                rutaGet("/api/pos/bar/ordenes", "BAR", "ADMIN"),

                // ── Pedidos: tomar, enviar, entregar ──
                rutaGet("/pedidos", "CAMARERO", "ADMIN", "CAJERO"),
                rutaGet("/pedidos/nuevo", "CAMARERO", "ADMIN", "CAJERO"),
                rutaPost("/pedidos/guardar", "CAMARERO", "ADMIN", "CAJERO"),
                rutaPost("/pedidos/entregar-todo", "CAMARERO", "ADMIN", "CAJERO"),
                rutaPost("/pedidos/entregar/5", "CAMARERO", "ADMIN", "CAJERO"),
                // cancelar con motivo: camarero (solo los suyos, lo valida la API) y admin; el cajero no
                rutaGet("/pedidos/eliminar/5", "CAMARERO", "ADMIN"),

                // ── Marcar listo desde cocina/barra y cambios de estado por AJAX ──
                rutaPost("/api/pos/pedidos/5/estado", "CAMARERO", "ADMIN", "CAJERO", "COCINA", "BAR"),
                rutaPost("/api/pos/pedidos/5/listo/COCINA", "CAMARERO", "ADMIN", "CAJERO", "COCINA", "BAR"),

                // ── Cobro: solo cajero y admin ──
                rutaGet("/cuentas", "ADMIN", "CAJERO"),
                rutaGet("/cuentas/9/pagos", "ADMIN", "CAJERO"),
                rutaPost("/cuentas/cobrar/9", "ADMIN", "CAJERO"),
                rutaGet("/api/pos/cuentas/9/resumen", "ADMIN", "CAJERO"),
                rutaGet("/api/pos/cuentas/9/items", "ADMIN", "CAJERO"),
                rutaPost("/api/pos/cuentas/9/cobrar", "ADMIN", "CAJERO"),
                rutaGet("/caja", "ADMIN", "CAJERO"),

                // ── Apoyo del POS (clientes, cuentas abiertas): camarero, cajero y admin ──
                rutaGet("/api/pos/clientes/buscar", "CAMARERO", "ADMIN", "CAJERO"),
                rutaGet("/api/pos/cuentas/abiertas", "CAMARERO", "ADMIN", "CAJERO"),

                // ── Administracion: solo admin ──
                rutaGet("/usuario", "ADMIN"),
                rutaGet("/producto", "ADMIN"),
                rutaGet("/categoria", "ADMIN"),
                rutaGet("/cliente", "ADMIN"),
                rutaGet("/mesa", "ADMIN"),
                rutaGet("/comedor", "ADMIN"),
                rutaGet("/facturas", "ADMIN", "CAJERO"),
                rutaGet("/facturas/1/ride", "ADMIN", "CAJERO"),
                rutaGet("/facturas/1/xml", "ADMIN", "CAJERO"),
                rutaGet("/facturas/1/pdf", "ADMIN", "CAJERO"),
                rutaPost("/facturas/1/correo", "ADMIN", "CAJERO"),
                rutaGet("/notas-credito", "ADMIN", "CAJERO"),
                rutaGet("/notas-credito/1/pdf", "ADMIN", "CAJERO"),
                rutaGet("/notas-credito/1/xml", "ADMIN", "CAJERO"),
                rutaPost("/notas-credito/1/reintentar", "ADMIN", "CAJERO"),
                rutaPost("/notas-credito/1/correo", "ADMIN", "CAJERO"),
                rutaGet("/api/facturas/1/lineas-nc", "ADMIN", "CAJERO"),
                rutaPost("/api/facturas/1/nota-credito", "ADMIN", "CAJERO"),
                rutaPost("/facturas/1/reintentar", "ADMIN", "CAJERO"),
                rutaPost("/api/facturas/cuenta/1", "ADMIN", "CAJERO"),
                rutaGet("/configuracion/facturacion", "ADMIN"),
                rutaPost("/configuracion/facturacion/firma", "ADMIN"),
                rutaPost("/configuracion/facturacion/firma/eliminar", "ADMIN"),
                rutaPost("/configuracion/facturacion/correo", "ADMIN"),
                rutaPost("/configuracion/facturacion/correo/eliminar", "ADMIN"),
                rutaPost("/configuracion/facturacion/correo/probar", "ADMIN"),
                rutaGet("/negocio", "ADMIN"),
                rutaPost("/negocio/guardar", "ADMIN"),
                rutaGet("/reportes", "ADMIN"));

        return rutas.stream().flatMap(r -> ROLES.stream().map(rol -> Arguments.of(r, rol)));
    }

    private MockHttpServletRequestBuilder peticion(Ruta ruta, String rol) {
        MockHttpServletRequestBuilder b = ruta.metodo() == HttpMethod.POST ? post(ruta.path()) : get(ruta.path());
        b.with(user("prueba").roles(rol));
        if (ruta.metodo() == HttpMethod.POST) {
            b.with(csrf());
        }
        return b;
    }

    @ParameterizedTest(name = "{1} en {0}")
    @MethodSource("matriz")
    void cadaRolSoloEntraDondeLeCorresponde(Ruta ruta, String rol) throws Exception {
        int estado = mvc.perform(peticion(ruta, rol)).andReturn().getResponse().getStatus();
        boolean denegado = estado == 403;

        assertThat(denegado)
                .as("%s %s con rol %s (estado %d): %s", ruta.metodo(), ruta.path(), rol, estado,
                        ruta.permitidos().contains(rol) ? "debia entrar" : "debia denegarse")
                .isEqualTo(!ruta.permitidos().contains(rol));
    }

    @ParameterizedTest(name = "sin sesion en {0}")
    @MethodSource("rutasPrivadas")
    void sinSesionTodoVaAlLogin(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().is3xxRedirection());
    }

    private static Stream<String> rutasPrivadas() {
        return Stream.of("/pedidos", "/cuentas", "/caja", "/cocina", "/bar", "/producto", "/reportes",
                "/api/pos/cuentas/abiertas");
    }

    // ───────── A donde llega cada rol al entrar ─────────

    @ParameterizedTest(name = "{0} aterriza en {1}")
    @MethodSource("aterrizajes")
    void cadaRolAterrizaEnSuPantalla(String rol, String destino) throws Exception {
        mvc.perform(get("/").with(user("prueba").roles(rol))).andExpect(redirectedUrl(destino));
    }

    private static Stream<Arguments> aterrizajes() {
        return Stream.of(
                Arguments.of("COCINA", "/cocina"),
                Arguments.of("BAR", "/bar"),
                Arguments.of("CAJERO", "/cuentas"),
                Arguments.of("CAMARERO", "/pedidos"),
                Arguments.of("ADMIN", "/dashboard"));
    }
}
