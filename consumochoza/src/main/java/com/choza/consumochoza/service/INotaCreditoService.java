package com.choza.consumochoza.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.choza.consumochoza.modelo.dto.LineaNotaCreditoDTO;
import com.choza.consumochoza.modelo.dto.NotaCreditoDTO;

public interface INotaCreditoService {

    /** Lo que queda por acreditar de cada linea de la factura. */
    List<LineaNotaCreditoDTO> lineas(int idFactura);

    /**
     * Emite la nota de credito de una factura autorizada.
     * @param items lineas y cantidades (cada una con "linea" y "cantidad"); vacio = todo lo que falte
     */
    NotaCreditoDTO emitir(int idFactura, String motivo, List<Map<String, Integer>> items);

    List<NotaCreditoDTO> listar(LocalDate fecha);

    NotaCreditoDTO obtener(int idNota);

    NotaCreditoDTO reintentar(int idNota);

    NotaCreditoDTO enviarCorreo(int idNota, String correo);

    byte[] pdf(int idNota);

    String xml(int idNota);
}
