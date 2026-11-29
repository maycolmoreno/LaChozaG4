package com.choza.consumochoza.controlador;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.choza.consumochoza.modelo.dto.NegocioDTO;
import com.choza.consumochoza.service.INegocioService;

import lombok.RequiredArgsConstructor;

/** Ajustes del negocio (solo ADMIN): nombre, logo, moneda y pie del comprobante. */
@Controller
@RequestMapping("/negocio")
@RequiredArgsConstructor
public class NegocioControlador {

    private final INegocioService negocioService;

    @GetMapping
    public String formulario(Model model) {
        model.addAttribute("ajustes", negocioService.obtener());
        return "Negocio/NegocioForm";
    }

    @PostMapping("/guardar")
    public String guardar(NegocioDTO ajustes, Model model, RedirectAttributes redirect) {
        try {
            negocioService.actualizar(ajustes);
            redirect.addFlashAttribute("mensajeOk", "Ajustes del negocio guardados.");
            return "redirect:/negocio";
        } catch (Exception e) {
            model.addAttribute("mensajeError", e.getMessage() != null && !e.getMessage().isBlank()
                    ? e.getMessage() : "No se pudieron guardar los ajustes del negocio.");
            model.addAttribute("ajustes", ajustes);
            return "Negocio/NegocioForm";
        }
    }
}
