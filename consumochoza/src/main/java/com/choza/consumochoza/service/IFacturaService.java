package com.choza.consumochoza.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.choza.consumochoza.modelo.dto.FacturaDTO;

public interface IFacturaService {

    /** Emite la factura de una cuenta cobrada. datos: identificacion, razonSocial, email, direccion, telefono. */
    FacturaDTO facturar(int idCuenta, Map<String, String> datos);

    List<FacturaDTO> listar(LocalDate fecha);

    FacturaDTO obtener(int idFactura);

    FacturaDTO reintentar(int idFactura);

    /** Envia la factura autorizada por correo (PDF y XML autorizado). Sin correo usa el de la factura. */
    FacturaDTO enviarCorreo(int idFactura, String correo);

    /** Factura imprimible en PDF. */
    byte[] pdf(int idFactura);

    /** XML firmado de la factura. */
    String xml(int idFactura);
}
