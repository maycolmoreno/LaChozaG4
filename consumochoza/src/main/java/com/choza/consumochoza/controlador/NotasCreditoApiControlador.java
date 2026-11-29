package com.choza.consumochoza.controlador;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.choza.consumochoza.modelo.dto.NotaCreditoDTO;
import com.choza.consumochoza.service.INotaCreditoService;

import lombok.RequiredArgsConstructor;

/** Emision de la nota de credito desde la pantalla de Facturas (JSON). Solo ADMIN y CAJERO. */
@RestController
@RequestMapping("/api/facturas")
@RequiredArgsConstructor
public class NotasCreditoApiControlador {

    private final INotaCreditoService notaCreditoService;

    /** Lo que queda por acreditar de cada linea de la factura. */
    @GetMapping("/{idFactura}/lineas-nc")
    public ResponseEntity<?> lineas(@PathVariable int idFactura) {
        try {
            return ResponseEntity.ok(notaCreditoService.lineas(idFactura));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", mensaje(e)));
        }
    }

    @PostMapping("/{idFactura}/nota-credito")
    public ResponseEntity<Map<String, Object>> emitir(@PathVariable int idFactura,
                                                       @RequestBody Map<String, Object> cuerpo) {
        try {
            String motivo = cuerpo.get("motivo") == null ? "" : String.valueOf(cuerpo.get("motivo"));
            List<Map<String, Integer>> items = new java.util.ArrayList<>();
            if (cuerpo.get("items") instanceof List<?> lista) {
                for (Object o : lista) {
                    if (o instanceof Map<?, ?> m && m.get("linea") instanceof Number linea
                            && m.get("cantidad") instanceof Number cantidad) {
                        items.add(Map.of("linea", linea.intValue(), "cantidad", cantidad.intValue()));
                    }
                }
            }
            NotaCreditoDTO n = notaCreditoService.emitir(idFactura, motivo, items);
            Map<String, Object> resp = new HashMap<>();
            resp.put("idnota", n.getIdnota());
            resp.put("numero", n.getNumero());
            resp.put("estado", n.getEstado());
            resp.put("total", n.getTotal());
            resp.put("mensajes", n.getMensajes());
            resp.put("correoEnviado", n.getCorreoEnviado() != null);
            resp.put("correoError", n.getCorreoError());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", mensaje(e)));
        }
    }

    private static String mensaje(Exception e) {
        return e.getMessage() != null ? e.getMessage() : "No se pudo completar la operación.";
    }
}
