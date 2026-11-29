package com.choza.consumochoza.controlador;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.choza.consumochoza.modelo.RideFactura;
import com.choza.consumochoza.modelo.dto.FacturaDTO;
import com.choza.consumochoza.service.IFacturaService;

import lombok.RequiredArgsConstructor;

/** Facturas electronicas: listado del dia, factura imprimible (RIDE), XML y reintento. Solo ADMIN y CAJERO. */
@Controller
@RequestMapping("/facturas")
@RequiredArgsConstructor
public class FacturasControlador {

    private final IFacturaService facturaService;
    private final com.choza.consumochoza.service.IConfiguracionFacturacionService configuracionService;

    @GetMapping
    public String listar(@RequestParam(value = "fecha", required = false)
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha, Model model) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now();
        List<FacturaDTO> facturas = List.of();
        try {
            facturas = facturaService.listar(dia);
        } catch (Exception e) {
            model.addAttribute("mensajeError", e.getMessage());
        }
        // aviso si falta la firma o esta por vencer (solo informativo: si no se puede consultar no se muestra)
        try {
            var firma = configuracionService.estadoFirma();
            if (firma != null) model.addAttribute("firmaEstado", firma);
        } catch (Exception ignorada) {
            // el aviso es opcional
        }
        model.addAttribute("fecha", dia);
        model.addAttribute("facturas", facturas);
        model.addAttribute("autorizadas", facturas.stream().filter(f -> "AUTORIZADA".equals(f.getEstado())).count());
        model.addAttribute("pendientes", facturas.stream().filter(FacturaDTO::isReintentable).count());
        model.addAttribute("rechazadas", facturas.stream().filter(f -> "RECHAZADA".equals(f.getEstado())).count());
        return "Factura/Facturas";
    }

    /** Factura imprimible (RIDE). */
    @GetMapping("/{id}/ride")
    public String ride(@PathVariable int id, Model model, RedirectAttributes redirect) {
        try {
            FacturaDTO f = facturaService.obtener(id);
            model.addAttribute("f", f);
            model.addAttribute("ride", RideFactura.desde(facturaService.xml(id)));
            return "Factura/Ride";
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
            return "redirect:/facturas";
        }
    }

    /** PDF de la factura (representacion impresa) para guardar o enviar. */
    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable int id) {
        FacturaDTO f = facturaService.obtener(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"factura-" + f.getNumero() + ".pdf\"")
                .body(facturaService.pdf(id));
    }

    /** Envia la factura autorizada al correo del cliente. */
    @PostMapping("/{id}/correo")
    public String enviarCorreo(@PathVariable int id, @RequestParam(value = "correo", required = false) String correo,
                               RedirectAttributes redirect) {
        LocalDate dia = LocalDate.now();
        try {
            FacturaDTO f = facturaService.enviarCorreo(id, correo);
            if (f.getFechaEmision() != null) dia = f.getFechaEmision().toLocalDate();
            redirect.addFlashAttribute("mensajeOk", "Factura " + f.getNumero() + " enviada a " + f.getEmail() + ".");
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
            try {
                FacturaDTO f = facturaService.obtener(id);
                if (f.getFechaEmision() != null) dia = f.getFechaEmision().toLocalDate();
            } catch (Exception ignorada) {
                // si no se puede consultar se vuelve a la fecha de hoy
            }
        }
        redirect.addAttribute("fecha", dia.toString());
        return "redirect:/facturas";
    }

    @GetMapping(value = "/{id}/xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> xml(@PathVariable int id) {
        FacturaDTO f = facturaService.obtener(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"factura-" + f.getNumero() + ".xml\"")
                .body(facturaService.xml(id));
    }

    @PostMapping("/{id}/reintentar")
    public String reintentar(@PathVariable int id, RedirectAttributes redirect) {
        LocalDate dia = LocalDate.now();
        try {
            FacturaDTO f = facturaService.reintentar(id);
            if (f.getFechaEmision() != null) dia = f.getFechaEmision().toLocalDate();
            if ("AUTORIZADA".equals(f.getEstado())) {
                redirect.addFlashAttribute("mensajeOk", "La factura " + f.getNumero() + " quedó autorizada por el SRI.");
            } else {
                redirect.addFlashAttribute("mensajeError", "La factura " + f.getNumero() + " sigue en estado "
                        + f.getEstado() + (f.getMensajes() != null ? ": " + f.getMensajes() : "."));
            }
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
        }
        redirect.addAttribute("fecha", dia.toString());
        return "redirect:/facturas";
    }
}
