package com.choza.consumochoza.controlador;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Pantalla de la barra (equivalente al KDS de cocina). Los datos se cargan por AJAX desde
 * {@code /api/pos/bar/ordenes} y el boton "Listo" usa {@code /api/pos/pedidos/{id}/estado}.
 */
@Controller
@RequestMapping("/bar")
public class BarControlador {

    @GetMapping
    public String verOrdenes() {
        return "Bar/Ordenes";
    }
}
