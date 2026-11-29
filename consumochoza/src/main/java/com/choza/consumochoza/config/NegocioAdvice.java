package com.choza.consumochoza.config;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.choza.consumochoza.modelo.dto.NegocioDTO;
import com.choza.consumochoza.service.INegocioService;

import lombok.RequiredArgsConstructor;

/** Pone los ajustes del negocio ("negocio") disponibles en todas las plantillas. */
@ControllerAdvice
@RequiredArgsConstructor
public class NegocioAdvice {

    private final INegocioService negocioService;

    @ModelAttribute("negocio")
    public NegocioDTO negocio() {
        var n = negocioService.obtener();
        return n != null ? n : new NegocioDTO();
    }
}
