package com.choza.consumochoza.controlador;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.choza.consumochoza.modelo.dto.FacturaDTO;
import com.choza.consumochoza.service.IFacturaService;

import lombok.RequiredArgsConstructor;

/** Emision de la factura desde la ventana de Cuentas (JSON). Solo ADMIN y CAJERO. */
@RestController
@RequestMapping("/api/facturas")
@RequiredArgsConstructor
public class FacturasApiControlador {

    private final IFacturaService facturaService;

    @PostMapping("/cuenta/{idCuenta}")
    public ResponseEntity<Map<String, Object>> facturar(@PathVariable int idCuenta,
                                                        @RequestBody(required = false) Map<String, String> datos) {
        try {
            FacturaDTO f = facturaService.facturar(idCuenta, datos != null ? datos : Map.of());
            Map<String, Object> resp = new HashMap<>();
            resp.put("idfactura", f.getIdfactura());
            resp.put("numero", f.getNumero());
            resp.put("estado", f.getEstado());
            resp.put("total", f.getTotal());
            resp.put("mensajes", f.getMensajes());
            resp.put("ambiente", f.getAmbiente());
            resp.put("correoEnviado", f.getCorreoEnviado() != null);
            resp.put("correoError", f.getCorreoError());
            resp.put("email", f.getEmail());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error",
                    e.getMessage() != null ? e.getMessage() : "No se pudo emitir la factura."));
        }
    }
}
