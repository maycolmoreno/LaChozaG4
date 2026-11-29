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

import com.choza.consumochoza.modelo.dto.NotaCreditoDTO;
import com.choza.consumochoza.service.INotaCreditoService;

import lombok.RequiredArgsConstructor;

/** Notas de credito electronicas: listado del dia, PDF, XML, reintento y correo. Solo ADMIN y CAJERO. */
@Controller
@RequestMapping("/notas-credito")
@RequiredArgsConstructor
public class NotasCreditoControlador {

    private final INotaCreditoService notaCreditoService;

    @GetMapping
    public String listar(@RequestParam(value = "fecha", required = false)
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha, Model model) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now();
        List<NotaCreditoDTO> notas = List.of();
        try {
            notas = notaCreditoService.listar(dia);
        } catch (Exception e) {
            model.addAttribute("mensajeError", e.getMessage());
        }
        model.addAttribute("fecha", dia);
        model.addAttribute("notas", notas);
        model.addAttribute("autorizadas", notas.stream().filter(n -> "AUTORIZADA".equals(n.getEstado())).count());
        model.addAttribute("pendientes", notas.stream().filter(NotaCreditoDTO::isReintentable).count());
        model.addAttribute("rechazadas", notas.stream().filter(n -> "RECHAZADA".equals(n.getEstado())).count());
        model.addAttribute("totalAcreditado", notas.stream().filter(n -> "AUTORIZADA".equals(n.getEstado()))
                .mapToDouble(NotaCreditoDTO::getTotal).sum());
        return "Factura/NotasCredito";
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable int id) {
        NotaCreditoDTO n = notaCreditoService.obtener(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"nota-credito-" + n.getNumero() + ".pdf\"")
                .body(notaCreditoService.pdf(id));
    }

    @GetMapping(value = "/{id}/xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> xml(@PathVariable int id) {
        NotaCreditoDTO n = notaCreditoService.obtener(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"nota-credito-" + n.getNumero() + ".xml\"")
                .body(notaCreditoService.xml(id));
    }

    @PostMapping("/{id}/reintentar")
    public String reintentar(@PathVariable int id, RedirectAttributes redirect) {
        LocalDate dia = LocalDate.now();
        try {
            NotaCreditoDTO n = notaCreditoService.reintentar(id);
            if (n.getFechaEmision() != null) dia = n.getFechaEmision().toLocalDate();
            if ("AUTORIZADA".equals(n.getEstado())) {
                redirect.addFlashAttribute("mensajeOk", "La nota de crédito " + n.getNumero() + " quedó autorizada por el SRI.");
            } else {
                redirect.addFlashAttribute("mensajeError", "La nota de crédito " + n.getNumero() + " sigue en estado "
                        + n.getEstado() + (n.getMensajes() != null ? ": " + n.getMensajes() : "."));
            }
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
        }
        redirect.addAttribute("fecha", dia.toString());
        return "redirect:/notas-credito";
    }

    @PostMapping("/{id}/correo")
    public String enviarCorreo(@PathVariable int id, @RequestParam(value = "correo", required = false) String correo,
                               RedirectAttributes redirect) {
        LocalDate dia = LocalDate.now();
        try {
            NotaCreditoDTO n = notaCreditoService.enviarCorreo(id, correo);
            if (n.getFechaEmision() != null) dia = n.getFechaEmision().toLocalDate();
            redirect.addFlashAttribute("mensajeOk", "Nota de crédito " + n.getNumero() + " enviada por correo"
                    + (correo != null && !correo.isBlank() ? " a " + correo.trim() : "") + ".");
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
            try {
                NotaCreditoDTO n = notaCreditoService.obtener(id);
                if (n.getFechaEmision() != null) dia = n.getFechaEmision().toLocalDate();
            } catch (Exception ignorada) {
                // si no se puede consultar se vuelve a la fecha de hoy
            }
        }
        redirect.addAttribute("fecha", dia.toString());
        return "redirect:/notas-credito";
    }
}
