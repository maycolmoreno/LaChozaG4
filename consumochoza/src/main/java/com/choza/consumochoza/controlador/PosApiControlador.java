package com.choza.consumochoza.controlador;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.choza.consumochoza.modelo.dto.ClienteDTO;
import com.choza.consumochoza.modelo.dto.CuentaDTO;
import com.choza.consumochoza.modelo.dto.PagoDTO;
import com.choza.consumochoza.modelo.dto.PedidoDTO;
import com.choza.consumochoza.modelo.dto.ProductoDTO;
import com.choza.consumochoza.modelo.dto.ReporteVentasDiaDTO;
import com.choza.consumochoza.service.ICategoriaService;
import com.choza.consumochoza.service.IClienteService;
import com.choza.consumochoza.service.ICuentaService;
import com.choza.consumochoza.service.IPagoService;
import com.choza.consumochoza.service.IPedidoService;
import com.choza.consumochoza.service.IProductoService;
import com.choza.consumochoza.service.IReporteService;

import lombok.RequiredArgsConstructor;

/**
 * Controlador REST API para endpoints JSON usados por el POS y otros componentes.
 * Separado de los controladores MVC para respetar el principio de responsabilidad única (SRP).
 */
@RestController
@RequestMapping("/api/pos")
@RequiredArgsConstructor
public class PosApiControlador {

    private final IClienteService clienteService;
    private final IPedidoService pedidoService;
    private final ICuentaService cuentaService;
    private final IProductoService productoService;
    private final IReporteService reporteService;
    private final ICategoriaService categoriaService;
    private final IPagoService pagoService;

    /**
     * Busca clientes por nombre o cédula para el autocompletado del POS.
     */
    @GetMapping("/clientes/buscar")
    public List<ClienteDTO> buscarClientes(@RequestParam String termino) {
        return clienteService.listarTodos().stream()
                .filter(c -> c.getNombre().toLowerCase().contains(termino.toLowerCase()) ||
                             (c.getCedula() != null && c.getCedula().contains(termino)))
                .toList();
    }

    /**
     * Crea un cliente rápido desde el POS (modal de nuevo cliente).
     */
    @PostMapping("/clientes/crear-rapido")
    public ClienteDTO crearClienteRapido(@RequestBody ClienteDTO cliente) {
        cliente.setEstado(true);
        return clienteService.crear(cliente);
    }

    /**
     * Obtiene pedidos de una mesa vinculados a cuentas ABIERTAS.
     * Así, la mesa se considera ocupada hasta que la cuenta se pague/cierre.
     */
    @GetMapping("/mesas/{idMesa}/pedidos-activos")
    public List<PedidoDTO> pedidosActivosPorMesa(@PathVariable int idMesa) {
        Set<String> cuentasAbiertasMesaCliente = new HashSet<>(
                cuentaService.listarAbiertas().stream()
                        .filter(c -> c.getMesa() != null && c.getCliente() != null && c.getMesa().getIdmesa() == idMesa)
                        .map(c -> c.getMesa().getIdmesa() + "-" + c.getCliente().getIdcliente())
                        .toList());

        return pedidoService.listarTodos().stream()
                .filter(p -> p.getMesa() != null
                        && p.getMesa().getIdmesa() == idMesa
                        && p.getCliente() != null
                        && cuentasAbiertasMesaCliente.contains(
                                p.getMesa().getIdmesa() + "-" + p.getCliente().getIdcliente())
                        && p.getEstado() != null
                        && !"CANCELADO".equalsIgnoreCase(p.getEstado()))
                .toList();
    }

    /**
     * Lista las cuentas abiertas para mostrar en el POS al seleccionar mesa.
     */
    @GetMapping("/cuentas/abiertas")
    public List<CuentaDTO> listarCuentasAbiertas() {
        return cuentaService.listarAbiertas();
    }

    /**
     * Cambia el estado de un pedido vía AJAX (ej. enviar a cocina desde el POS).
     */
    @PatchMapping("/pedidos/{id}/estado")
    public ResponseEntity<Map<String, Object>> cambiarEstadoPedido(
            @PathVariable int id, @RequestBody Map<String, String> body) {
        String nuevoEstado = body.get("estado");
        if (nuevoEstado == null || nuevoEstado.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Estado requerido"));
        }
        try {
            PedidoDTO actualizado = pedidoService.cambiarEstado(id, nuevoEstado);
            Map<String, Object> resp = new HashMap<>();
            resp.put("idpedido", actualizado.getIdpedido());
            resp.put("estado", actualizado.getEstado());
            resp.put("mensaje", "Estado actualizado a " + nuevoEstado);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** Cocina o barra marcan lista SU parte del pedido; el pedido avanza cuando todas las partes estan listas. */
    @PatchMapping("/pedidos/{id}/listo/{destino}")
    public ResponseEntity<Map<String, Object>> marcarListo(@PathVariable int id, @PathVariable String destino) {
        try {
            PedidoDTO actualizado = pedidoService.marcarListo(id, destino.trim().toUpperCase());
            Map<String, Object> resp = new HashMap<>();
            resp.put("idpedido", actualizado.getIdpedido());
            resp.put("estado", actualizado.getEstado());
            resp.put("cocinaLista", actualizado.isCocinaLista());
            resp.put("barLista", actualizado.isBarLista());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", mensajeDe(e)));
        }
    }

    /**
     * Resumen de cobro de una cuenta (total, pagado, saldo) para el cobro desde el mapa de mesas.
     * Los pagos anulados no cuentan.
     */
    @GetMapping("/cuentas/{id}/resumen")
    public ResponseEntity<Map<String, Object>> resumenCuenta(@PathVariable int id) {
        try {
            CuentaDTO cuenta = cuentaService.obtenerPorId(id);
            double pagado = pagoService.listarPorCuenta(id).stream()
                    .filter(p -> !p.isAnulado())
                    .mapToDouble(PagoDTO::getMonto).sum();
            double saldo = Math.max(0.0, redondear(cuenta.getTotal() - pagado));

            long pedidosEnProceso = 0;
            if (cuenta.getMesa() != null) {
                int idMesa = cuenta.getMesa().getIdmesa();
                pedidosEnProceso = pedidoService.listarTodos().stream()
                        .filter(p -> p.getMesa() != null && p.getMesa().getIdmesa() == idMesa)
                        .filter(p -> java.util.List.of("PENDIENTE", "EN_COCINA", "EN_BAR", "LISTO_PARA_ENTREGA")
                                .contains(p.getEstado()))
                        .count();
            }

            Map<String, Object> resp = new HashMap<>();
            resp.put("idcuenta", cuenta.getIdcuenta());
            resp.put("estado", cuenta.getEstado());
            resp.put("total", redondear(cuenta.getTotal()));
            resp.put("pagado", redondear(pagado));
            resp.put("saldo", saldo);
            resp.put("mesa", cuenta.getMesa() != null ? cuenta.getMesa().getNumero() : null);
            resp.put("cliente", cuenta.getCliente() != null ? cuenta.getCliente().getNombre() : null);
            resp.put("pedidosEnProceso", pedidosEnProceso);
            try {
                var iva = cuentaService.obtenerDesgloseIva(id);
                if (iva != null) {
                    resp.put("iva", iva.getTotalIva());
                    resp.put("subtotalSinIva", iva.getSubtotalSinIva());
                }
            } catch (Exception ignorado) {
                // el desglose es informativo: si falla no impide cobrar
            }
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", mensajeDe(e)));
        }
    }

    /**
     * Cobra el saldo pendiente de la cuenta en efectivo. Si se informa lo recibido, calcula el cambio.
     * Las transferencias requieren comprobante y se registran en la pantalla de pagos de la cuenta.
     */
    /** Lineas de la cuenta con unidades por pagar (division por productos). Solo se devuelven las pendientes. */
    @GetMapping("/cuentas/{id}/items")
    public ResponseEntity<?> itemsDeCuenta(@PathVariable int id) {
        try {
            return ResponseEntity.ok(pagoService.listarItemsPendientes(id).stream()
                    .filter(i -> i.getPendiente() > 0)
                    .toList());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", mensajeDe(e)));
        }
    }

    @PostMapping("/cuentas/{id}/cobrar")
    public ResponseEntity<Map<String, Object>> cobrarCuenta(@PathVariable int id,
                                                           @RequestBody Map<String, Object> body) {
        try {
            String metodo = String.valueOf(body.getOrDefault("metodo", "EFECTIVO")).trim().toUpperCase();
            if (!"EFECTIVO".equals(metodo)) {
                return ResponseEntity.badRequest().body(Map.of("error",
                        "Las transferencias necesitan comprobante: usa la pantalla de pagos de la cuenta."));
            }

            CuentaDTO cuenta = cuentaService.obtenerPorId(id);
            if (!"ABIERTA".equalsIgnoreCase(cuenta.getEstado())) {
                return ResponseEntity.badRequest().body(Map.of("error", "Solo se pueden cobrar cuentas abiertas."));
            }
            double pagado = pagoService.listarPorCuenta(id).stream()
                    .filter(p -> !p.isAnulado())
                    .mapToDouble(PagoDTO::getMonto).sum();
            double saldo = redondear(cuenta.getTotal() - pagado);
            if (saldo <= 0) {
                return ResponseEntity.badRequest().body(Map.of("error", "La cuenta ya no tiene saldo pendiente."));
            }

            // Cuenta dividida por productos: se cobran unidades concretas y el monto es la suma de sus precios.
            java.util.List<Map<String, Integer>> items = null;
            String resumenItems = null;
            double monto;
            Object itemsRaw = body.get("items");
            if (itemsRaw instanceof java.util.List<?> lista && !lista.isEmpty()) {
                Map<Integer, com.choza.consumochoza.modelo.dto.ItemPendienteDTO> pendientes = new HashMap<>();
                pagoService.listarItemsPendientes(id).forEach(i -> pendientes.put(i.getIddetalle(), i));
                items = new java.util.ArrayList<>();
                java.util.List<String> nombres = new java.util.ArrayList<>();
                double suma = 0.0;
                for (Object fila : lista) {
                    Map<?, ?> m = (Map<?, ?>) fila;
                    int idDetalle = ((Number) m.get("iddetalle")).intValue();
                    int cantidad = ((Number) m.get("cantidad")).intValue();
                    var linea = pendientes.get(idDetalle);
                    if (linea == null) {
                        return ResponseEntity.badRequest().body(Map.of("error",
                                "Uno de los productos no pertenece a esta cuenta."));
                    }
                    if (cantidad <= 0 || cantidad > linea.getPendiente()) {
                        return ResponseEntity.badRequest().body(Map.of("error",
                                "De '" + linea.getProducto() + "' solo quedan " + linea.getPendiente() + " por pagar."));
                    }
                    items.add(Map.of("iddetalle", idDetalle, "cantidad", cantidad));
                    nombres.add(cantidad + "x " + linea.getProducto());
                    suma += cantidad * linea.getPrecioUnitario();
                }
                monto = redondear(suma);
                resumenItems = String.join(", ", nombres);
            } else {
                // Monto a cobrar: todo el saldo por defecto; menos si se divide la cuenta o se abona.
                monto = redondear(numero(body.get("monto"), saldo));
            }
            if (monto <= 0) {
                return ResponseEntity.badRequest().body(Map.of("error", "El monto a cobrar debe ser mayor a 0."));
            }
            if (monto - saldo > 0.005) {
                return ResponseEntity.badRequest().body(Map.of("error",
                        "El monto a cobrar no puede exceder el saldo pendiente ($" + String.format(java.util.Locale.US, "%.2f", saldo) + ")."));
            }
            // La propina es voluntaria y va aparte: no reduce el saldo de la cuenta.
            double propina = redondear(numero(body.get("propina"), 0.0));
            if (propina < 0) {
                return ResponseEntity.badRequest().body(Map.of("error", "La propina no puede ser negativa."));
            }

            String referencia = "COBRO-MAPA";
            double cambio = 0.0;
            Object recibidoRaw = body.get("montoRecibido");
            if (recibidoRaw != null && !String.valueOf(recibidoRaw).isBlank()) {
                double recibido = Double.parseDouble(String.valueOf(recibidoRaw));
                double aRecibir = redondear(monto + propina);
                if (recibido < aRecibir) {
                    return ResponseEntity.badRequest().body(Map.of("error",
                            "El valor recibido no puede ser menor a lo que se cobra ($"
                                    + String.format(java.util.Locale.US, "%.2f", aRecibir) + ")."));
                }
                cambio = redondear(recibido - aRecibir);
                referencia = String.format(java.util.Locale.US, "RECIBIDO: %.2f | CAMBIO: %.2f", recibido, cambio);
            }
            if (propina > 0) {
                referencia += String.format(java.util.Locale.US, " | PROPINA: %.2f", propina);
            }
            String parte = textoParte(body.get("parte"));
            if (parte != null) {
                referencia += " | PARTE " + parte;
            }
            if (resumenItems != null) {
                referencia += " | ITEMS: " + resumenItems;
            }
            if (referencia.length() > 120) {
                referencia = referencia.substring(0, 120);
            }

            var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            String usuario = auth != null ? auth.getName() : "sistema";
            if (items != null) {
                pagoService.registrarPagoPorItems(id, items, monto, propina, "EFECTIVO", referencia, usuario);
            } else {
                pagoService.registrarPago(id, monto, propina, "EFECTIVO", referencia, usuario);
            }

            Map<String, Object> resp = new HashMap<>();
            resp.put("cobrado", monto);
            resp.put("propina", propina);
            resp.put("cambio", cambio);
            resp.put("saldoRestante", Math.max(0.0, redondear(saldo - monto)));
            resp.put("mensaje", "Pago registrado.");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", mensajeDe(e)));
        }
    }

    private static double numero(Object valor, double porDefecto) {
        if (valor == null || String.valueOf(valor).isBlank()) {
            return porDefecto;
        }
        return Double.parseDouble(String.valueOf(valor));
    }

    /** "2/3" (parte 2 de 3) cuando se divide la cuenta; cualquier otra cosa se ignora. */
    private static String textoParte(Object valor) {
        if (valor == null) {
            return null;
        }
        String texto = String.valueOf(valor).trim();
        return texto.matches("\\d{1,2}/\\d{1,2}") ? texto : null;
    }

    private static double redondear(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }

    /** Extrae el mensaje de negocio de la respuesta de la API ({"mensaje": "..."}) si existe. */
    private static String mensajeDe(Exception e) {
        if (e instanceof org.springframework.web.reactive.function.client.WebClientResponseException webEx) {
            String cuerpo = webEx.getResponseBodyAsString();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"mensaje\"\\s*:\\s*\"([^\"]*)\"").matcher(cuerpo);
            if (m.find()) {
                return m.group(1);
            }
            if (cuerpo != null && !cuerpo.isBlank()) {
                return cuerpo;
            }
        }
        return e.getMessage() != null ? e.getMessage() : "No se pudo completar la operacion.";
    }

    /**
     * Devuelve productos activos con stock actualizado para refrescar el POS.
     */
    @GetMapping("/productos/activos")
    public List<ProductoDTO> listarProductosActivos() {
        return productoService.listarActivos();
    }

    /**
     * Devuelve la cantidad de pedidos en estado LISTO_PARA_ENTREGA.
     * Usado por el JS de notificaciones para alertar al mesero.
     */
    @GetMapping("/pedidos-listos-count")
    public Map<String, Object> contarPedidosListos() {
        long count = pedidoService.listarTodos().stream()
                .filter(p -> "LISTO_PARA_ENTREGA".equalsIgnoreCase(p.getEstado()))
                .count();
        return Map.of("count", count);
    }

    /**
     * Resumen rápido de ventas del día para el header del POS.
     */
    @GetMapping("/ventas-hoy")
    public Map<String, Object> ventasHoy() {
        Map<String, Object> resumen = new HashMap<>();
        try {
            ReporteVentasDiaDTO reporte = reporteService.obtenerVentasDia(LocalDate.now());
            resumen.put("totalVentas", reporte != null ? reporte.getTotalVentas() : 0);
            resumen.put("numeroPedidos", reporte != null ? reporte.getNumeroPedidos() : 0);
            resumen.put("ticketPromedio", reporte != null ? reporte.getTicketPromedio() : 0);
        } catch (Exception e) {
            resumen.put("totalVentas", 0);
            resumen.put("numeroPedidos", 0);
            resumen.put("ticketPromedio", 0);
        }
        return resumen;
    }

    /**
     * Devuelve los pedidos EN_COCINA como JSON para el KDS (Kitchen Display System).
     * Filtra items de categoría BAR (no requieren preparación en cocina).
     */
    @GetMapping("/cocina/ordenes")
    public List<PedidoDTO> listarOrdenesCocina() {
        Set<Integer> categoriasBarIds = categoriaService.listarTodas().stream()
                .filter(c -> c.getNombre() != null && c.getNombre().trim().equalsIgnoreCase("BAR"))
                .map(c -> c.getIdcategoria())
                .collect(java.util.stream.Collectors.toSet());

        Map<Integer, ProductoDTO> productosMap = productoService.listarActivos().stream()
                .collect(Collectors.toMap(ProductoDTO::getIdproducto, p -> p));

        // Pedidos en produccion donde cocina aun tiene trabajo pendiente (un pedido mixto aparece aqui
        // hasta que cocina marca su parte, aunque la barra ya haya terminado la suya).
        return pedidoService.listarProduccion("COCINA").stream()
                .map(this::rehidratarPedidoSiHaceFalta)
                .peek(p -> p.setDetalle(filtrarDetalleCocina(p, categoriasBarIds, productosMap)))
                .toList();
    }

    private PedidoDTO rehidratarPedidoSiHaceFalta(PedidoDTO pedido) {
        if (pedido == null) {
            return null;
        }

        if (pedido.getDetalle() != null && !pedido.getDetalle().isEmpty()) {
            return pedido;
        }

        try {
            PedidoDTO completo = pedidoService.obtenerPorId(pedido.getIdpedido());
            return completo != null ? completo : pedido;
        } catch (Exception ex) {
            return pedido;
        }
    }

    private List<com.choza.consumochoza.modelo.dto.PedidoDetalleDTO> filtrarDetalleCocina(
            PedidoDTO pedido,
            Set<Integer> categoriasBarIds,
            Map<Integer, ProductoDTO> productosMap) {
        if (pedido == null || pedido.getDetalle() == null) {
            return List.of();
        }

        return pedido.getDetalle().stream()
                .filter(det -> det != null && det.getCantidad() > 0)
                .filter(det -> !esDetalleBar(det, categoriasBarIds, productosMap))
                .filter(det -> !esServicio(det, productosMap)) // las entradas de piscina no se preparan
                .toList();
    }

    /**
     * Devuelve los pedidos EN_BAR como JSON para la pantalla de barra. Solo conserva los items de la
     * categoria BAR.
     */
    @GetMapping("/bar/ordenes")
    public List<PedidoDTO> listarOrdenesBar() {
        Set<Integer> categoriasBarIds = categoriaService.listarTodas().stream()
                .filter(c -> c.getNombre() != null && c.getNombre().trim().equalsIgnoreCase("BAR"))
                .map(c -> c.getIdcategoria())
                .collect(java.util.stream.Collectors.toSet());

        Map<Integer, ProductoDTO> productosMap = productoService.listarActivos().stream()
                .collect(Collectors.toMap(ProductoDTO::getIdproducto, p -> p));

        return pedidoService.listarProduccion("BAR").stream()
                .map(this::rehidratarPedidoSiHaceFalta)
                .peek(p -> p.setDetalle(p.getDetalle() == null ? List.of()
                        : p.getDetalle().stream()
                                .filter(det -> det != null && det.getCantidad() > 0)
                                .filter(det -> esDetalleBar(det, categoriasBarIds, productosMap))
                                .toList()))
                .toList();
    }

    private boolean esServicio(com.choza.consumochoza.modelo.dto.PedidoDetalleDTO detalle,
                               Map<Integer, ProductoDTO> productosMap) {
        if (detalle == null) {
            return false;
        }
        int id = detalle.getProducto() != null && detalle.getProducto().getIdproducto() > 0
                ? detalle.getProducto().getIdproducto()
                : detalle.getIdProducto();
        ProductoDTO producto = productosMap.get(id);
        return producto != null && !producto.isControlaStock();
    }

    private boolean esDetalleBar(com.choza.consumochoza.modelo.dto.PedidoDetalleDTO detalle,
                                 Set<Integer> categoriasBarIds,
                                 Map<Integer, ProductoDTO> productosMap) {
        if (detalle == null || categoriasBarIds == null || categoriasBarIds.isEmpty()) {
            return false;
        }
        if (detalle.getProducto() != null && detalle.getProducto().getCategoriaId() > 0) {
            return categoriasBarIds.contains(detalle.getProducto().getCategoriaId());
        }
        if (detalle.getIdProducto() <= 0) {
            return false;
        }

        ProductoDTO producto = productosMap.get(detalle.getIdProducto());
        return producto != null && categoriasBarIds.contains(producto.getCategoriaId());
    }
}
