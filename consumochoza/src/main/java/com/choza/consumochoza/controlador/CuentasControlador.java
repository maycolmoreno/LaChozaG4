package com.choza.consumochoza.controlador;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.choza.consumochoza.modelo.dto.ComprobanteDTO;
import com.choza.consumochoza.modelo.dto.CuentaDTO;
import com.choza.consumochoza.modelo.dto.DropboxEstadoDTO;
import com.choza.consumochoza.modelo.dto.PagoDTO;
import com.choza.consumochoza.service.ApiClientException;
import com.choza.consumochoza.service.IClienteService;
import com.choza.consumochoza.service.ICuentaService;
import com.choza.consumochoza.service.IPagoService;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/cuentas")
@RequiredArgsConstructor
public class CuentasControlador {

    private final ICuentaService cuentaService;
    private final IPagoService pagoService;
    private final IClienteService clienteService;

    @GetMapping
    public String listarCuentas(
            @org.springframework.web.bind.annotation.RequestParam(name = "estado", required = false) String estado,
            @org.springframework.web.bind.annotation.RequestParam(name = "fechaDesde", required = false) String fechaDesde,
            @org.springframework.web.bind.annotation.RequestParam(name = "fechaHasta", required = false) String fechaHasta,
            @org.springframework.web.bind.annotation.RequestParam(name = "todo", required = false) String todo,
            Model model) {

        // Por defecto mostrar solo cuentas ABIERTAS (pendientes de pago)
        if (estado == null || estado.isBlank()) {
            estado = "ABIERTA";
        }

        model.addAttribute("cuentasAbiertas", 0L);
        model.addAttribute("totalAbiertas", 0.0);
        model.addAttribute("cuentasPagadasHoy", 0L);
        model.addAttribute("cuentasAnuladasHoy", 0L);
        model.addAttribute("soloHoy", false);

        List<CuentaDTO> cuentas;
        try {
            cuentas = cuentaService.listarTodas();
        } catch (Exception ex) {
            model.addAttribute("cuentas", List.of());
            model.addAttribute("filtroEstado", estado.toUpperCase());
            model.addAttribute("fechaDesde", fechaDesde);
            model.addAttribute("fechaHasta", fechaHasta);
            model.addAttribute("mensajeError", ex.getMessage());
            return "Cuenta/Cuentas";
        }

        // Resumen para las pestañas: lo pendiente de cobro y lo ocurrido hoy
        LocalDate hoy = LocalDate.now();
        List<CuentaDTO> todas = cuentas;
        long abiertas = todas.stream().filter(c -> "ABIERTA".equalsIgnoreCase(c.getEstado())).count();
        double totalAbiertas = todas.stream().filter(c -> "ABIERTA".equalsIgnoreCase(c.getEstado()))
                .mapToDouble(CuentaDTO::getTotal).sum();
        long pagadasHoy = todas.stream().filter(c -> "PAGADA".equalsIgnoreCase(c.getEstado()) && esDelDia(c, hoy)).count();
        long anuladasHoy = todas.stream().filter(c -> "ANULADA".equalsIgnoreCase(c.getEstado()) && esDelDia(c, hoy)).count();
        model.addAttribute("cuentasAbiertas", abiertas);
        model.addAttribute("totalAbiertas", totalAbiertas);
        model.addAttribute("cuentasPagadasHoy", pagadasHoy);
        model.addAttribute("cuentasAnuladasHoy", anuladasHoy);

        // Filtro por estado (ABIERTA, PAGADA, ANULADA)
        if (estado != null && !estado.isBlank() && !"TODAS".equalsIgnoreCase(estado)) {
            String estadoUpper = estado.toUpperCase();
            cuentas = cuentas.stream()
                    .filter(c -> c.getEstado() != null && c.getEstado().equalsIgnoreCase(estadoUpper))
                    .toList();
        }

        // Filtro por rango de fechas de apertura
        LocalDate desde = null;
        LocalDate hasta = null;
        if (fechaDesde != null && !fechaDesde.isBlank()) {
            desde = LocalDate.parse(fechaDesde);
        }
        if (fechaHasta != null && !fechaHasta.isBlank()) {
            hasta = LocalDate.parse(fechaHasta);
        }
        // Las cuentas por cobrar se muestran todas. El historial (pagadas, anuladas, todas) abre en "hoy" para no
        // listar toda la historia; con fechas o con todo=1 se ve el resto.
        boolean soloHoy = false;
        if (desde == null && hasta == null && todo == null && !"ABIERTA".equalsIgnoreCase(estado)) {
            desde = hoy;
            hasta = hoy;
            soloHoy = true;
        }
        if (desde != null || hasta != null) {
            LocalDate finalDesde = desde;
            LocalDate finalHasta = hasta;
            cuentas = cuentas.stream()
                    .filter(c -> {
                        LocalDate f = fechaReferencia(c);
                        if (f == null) return false;
                        boolean okDesde = finalDesde == null || !f.isBefore(finalDesde);
                        boolean okHasta = finalHasta == null || !f.isAfter(finalHasta);
                        return okDesde && okHasta;
                    })
                    .toList();
        }
        model.addAttribute("soloHoy", soloHoy);

        cuentas = cuentas.stream()
                .sorted(Comparator
                        .comparing(CuentaDTO::getFechaApertura, Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed()
                        .thenComparing(CuentaDTO::getIdcuenta, Comparator.reverseOrder()))
                .toList();

        model.addAttribute("cuentas", cuentas);
        model.addAttribute("filtroEstado", (estado == null || estado.isBlank()) ? "TODAS" : estado.toUpperCase());
        model.addAttribute("fechaDesde", fechaDesde);
        model.addAttribute("fechaHasta", fechaHasta);

        return "Cuenta/Cuentas";
    }

    /** Fecha que ubica la cuenta en el tiempo: la de cierre si ya se cerro, o la de apertura. */
    private static LocalDate fechaReferencia(CuentaDTO c) {
        if (!"ABIERTA".equalsIgnoreCase(c.getEstado()) && c.getFechaCierre() != null) {
            return c.getFechaCierre().toLocalDate();
        }
        return c.getFechaApertura() != null ? c.getFechaApertura().toLocalDate() : null;
    }

    private static boolean esDelDia(CuentaDTO c, LocalDate dia) {
        return dia.equals(fechaReferencia(c));
    }

    @PostMapping("/cobrar/{id}")
    public String cobrarCuenta(
            @PathVariable("id") int idcuenta,
            @org.springframework.web.bind.annotation.RequestParam(name = "origen", required = false) String origen,
            RedirectAttributes redirectAttributes) {
        try {
            CuentaDTO cuenta = cuentaService.obtenerPorId(idcuenta);
            if (!"ABIERTA".equalsIgnoreCase(cuenta.getEstado())) {
                redirectAttributes.addFlashAttribute("mensajeError", "Solo se pueden cobrar cuentas abiertas.");
            } else {
                List<PagoDTO> pagos = pagoService.listarPorCuenta(idcuenta);
                double totalPagado = pagos.stream().filter(p -> !p.isAnulado()).mapToDouble(PagoDTO::getMonto).sum();
                double saldoPendiente = cuenta.getTotal() - totalPagado;

                if (saldoPendiente <= 0) {
                    redirectAttributes.addFlashAttribute("mensajeError",
                            "La cuenta ya no tiene saldo pendiente.");
                } else {
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    String username = auth != null ? auth.getName() : "sistema";

                    pagoService.registrarPago(
                            idcuenta,
                            saldoPendiente,
                            "EFECTIVO",
                            "COBRO-RAPIDO",
                            username);
                    redirectAttributes.addFlashAttribute("mensajeExito",
                            "Cuenta cobrada correctamente y pago registrado.");
                }
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("mensajeError",
                    mensajeParaAlerta("No se pudo cobrar la cuenta.", e));
        }
        // Si viene desde la lista de pedidos, regresar allí; de lo contrario, a cuentas
        if (origen != null && origen.equalsIgnoreCase("pedidos")) {
            return "redirect:/pedidos";
        }
        return "redirect:/cuentas";
    }

    @PostMapping("/anular/{id}")
    public String anularCuenta(@PathVariable("id") int idcuenta, RedirectAttributes redirectAttributes) {
        try {
            cuentaService.cambiarEstado(idcuenta, "ANULADA");
            redirectAttributes.addFlashAttribute("mensajeExito", "Cuenta anulada correctamente.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("mensajeError",
                    mensajeParaAlerta("No se pudo anular la cuenta.", e));
        }
        return "redirect:/cuentas";
    }

    @PostMapping("/{id}/asignar-cliente")
    public String asignarCliente(
            @PathVariable("id") int idcuenta,
            @RequestParam("idCliente") int idCliente,
            @RequestParam(name = "origen", required = false) String origen,
            RedirectAttributes redirectAttributes) {
        try {
            cuentaService.asignarCliente(idcuenta, idCliente);
            redirectAttributes.addFlashAttribute("mensajeExito", "Cliente asignado correctamente.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("mensajeError",
                    mensajeParaAlerta("No se pudo asignar el cliente.", e));
        }
        String redirect = "redirect:/cuentas/" + idcuenta + "/pagos";
        if (origen != null && !origen.isBlank()) redirect += "?origen=" + origen;
        return redirect;
    }

    @GetMapping("/{id}/pagos")
    public String verPagosCuenta(
            @PathVariable("id") int idcuenta,
            @RequestParam(name = "origen", required = false) String origen,
            Model model) {
        CuentaDTO cuenta = cuentaService.obtenerPorId(idcuenta);
        List<PagoDTO> pagos;
        try {
            pagos = pagoService.listarPorCuenta(idcuenta).stream()
                    .sorted(Comparator
                            .comparing(PagoDTO::getFecha, Comparator.nullsLast(Comparator.naturalOrder()))
                            .reversed()
                            .thenComparing(PagoDTO::getIdpago, Comparator.reverseOrder()))
                    .toList();
        } catch (Exception ex) {
            pagos = List.of();
            model.addAttribute("mensajeError", ex.getMessage());
        }

        double totalPagado = pagos.stream().filter(p -> !p.isAnulado()).mapToDouble(PagoDTO::getMonto).sum();
        double saldoPendiente = cuenta.getTotal() - totalPagado;
        if (saldoPendiente < 0) {
            saldoPendiente = 0.0;
        }

        Map<Integer, ComprobanteDTO> comprobantesPorPago = new LinkedHashMap<>();
        DropboxEstadoDTO dropboxEstado = pagoService.obtenerEstadoDropbox(idcuenta);
        pagos.stream()
                .filter(p -> "TRANSFERENCIA".equalsIgnoreCase(p.getMetodo()))
                .forEach(p -> {
                    try {
                        ComprobanteDTO comprobante = pagoService.obtenerComprobante(idcuenta, p.getIdpago());
                        if (comprobante != null) {
                            comprobantesPorPago.put(p.getIdpago(), comprobante);
                        }
                    } catch (Exception ex) {
                        // No bloquear la vista si un comprobante puntual no puede recuperarse.
                    }
                });

        model.addAttribute("cuenta", cuenta);
        model.addAttribute("pagos", pagos);
        model.addAttribute("totalPagado", totalPagado);
        model.addAttribute("saldoPendiente", saldoPendiente);
        model.addAttribute("comprobantesPorPago", comprobantesPorPago);
        model.addAttribute("dropboxEstado", dropboxEstado);
        model.addAttribute("origen", origen);
        model.addAttribute("clientes", clienteService.listarTodos());
        return "Cuenta/PagosCuenta";
    }

    @PostMapping("/{id}/pagos")
    public String registrarPago(@PathVariable("id") int idcuenta,
            @RequestParam("monto") double monto,
            @RequestParam("metodo") String metodo,
            @RequestParam(name = "referencia", required = false) String referencia,
            @RequestParam(name = "montoRecibido", required = false) Double montoRecibido,
            @RequestParam(name = "propina", required = false, defaultValue = "0") double propina,
            @RequestParam(name = "canalTransferencia", required = false) String canalTransferencia,
            @RequestParam(name = "nroOperacion", required = false) String nroOperacion,
            @RequestParam(name = "archivoComprobante", required = false) MultipartFile archivoComprobante,
            @RequestParam(name = "origen", required = false) String origen,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "sistema";

        try {
            String metodoNormalizado = metodo == null ? "" : metodo.trim().toUpperCase();
            String referenciaFinal = referencia == null ? "" : referencia.trim();
            boolean esTransferencia = "TRANSFERENCIA".equals(metodoNormalizado);

            if (propina < 0) {
                throw new IllegalArgumentException("La propina no puede ser negativa.");
            }
            if ("EFECTIVO".equals(metodoNormalizado) && montoRecibido != null) {
                // Lo recibido cubre el monto de la cuenta mas la propina (que va aparte del saldo).
                if (montoRecibido < monto + propina) {
                    throw new IllegalArgumentException("El valor recibido no puede ser menor al monto a cobrar.");
                }
                double cambio = montoRecibido - monto - propina;
                referenciaFinal = String.format("RECIBIDO: %.2f | CAMBIO: %.2f", montoRecibido, cambio);
            }

            if (esTransferencia) {
                DropboxEstadoDTO dropboxEstado = pagoService.obtenerEstadoDropbox(idcuenta);
                if (dropboxEstado == null || !dropboxEstado.isDisponible()) {
                    throw new IllegalStateException(dropboxEstado != null && dropboxEstado.getMensaje() != null
                            ? dropboxEstado.getMensaje()
                            : "Dropbox no disponible en este momento.");
                }
                if (canalTransferencia == null || canalTransferencia.isBlank()) {
                    throw new IllegalArgumentException("Debe seleccionar la plataforma de transferencia.");
                }
                if (archivoComprobante == null || archivoComprobante.isEmpty()) {
                    throw new IllegalArgumentException("Debe adjuntar la imagen del comprobante de transferencia.");
                }
                String canalNormalizado = canalTransferencia.trim().toUpperCase();
                String canalDescripcion;
                if (canalNormalizado.contains("DE_UNA")
                        || canalNormalizado.contains("UNA_BANCO_PICHINCHA")
                        || "UNA".equals(canalNormalizado)) {
                    canalDescripcion = "DE UNA - BANCO PICHINCHA";
                } else {
                    canalDescripcion = "AHORITA - BANCO DE LOJA";
                }

                StringBuilder ref = new StringBuilder(canalDescripcion);
                if (nroOperacion != null && !nroOperacion.isBlank()) {
                    ref.append(" | OP: ").append(nroOperacion.trim());
                }
                referenciaFinal = ref.toString();
            }

            PagoDTO pago = pagoService.registrarPago(idcuenta, monto, propina, metodoNormalizado, referenciaFinal, username);
            if (esTransferencia) {
                pagoService.subirComprobante(idcuenta, pago.getIdpago(), archivoComprobante, username);
                redirectAttributes.addFlashAttribute("mensajeExito",
                        "Pago registrado y comprobante subido correctamente a Dropbox.");
            } else {
                redirectAttributes.addFlashAttribute("mensajeExito", "Pago registrado correctamente.");
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("mensajeError",
                    mensajeParaAlerta("No se pudo registrar el pago.", e));
        }
        if (origen != null && !origen.isBlank()) {
            return "redirect:/cuentas/" + idcuenta + "/pagos?origen=" + origen;
        }
        return "redirect:/cuentas/" + idcuenta + "/pagos";
    }

    private String mensajeParaAlerta(String mensajeBase, Exception ex) {
        String detalle = ex.getMessage();
        if (ex instanceof ApiClientException || ex instanceof IllegalArgumentException || ex instanceof IllegalStateException) {
            return detalle == null || detalle.isBlank() ? mensajeBase : detalle;
        }
        if (detalle != null && (detalle.contains("400 Bad Request") || detalle.contains("403 Forbidden"))) {
            return mensajeBase;
        }
        return detalle == null || detalle.isBlank()
                ? mensajeBase
                : mensajeBase + " " + detalle;
    }
}
