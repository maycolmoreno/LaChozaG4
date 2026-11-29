package com.choza.consumochoza.service;

import com.choza.consumochoza.modelo.dto.EstadoCorreoDTO;
import com.choza.consumochoza.modelo.dto.EstadoFirmaDTO;

/** Firma electronica y correo de la facturacion (administrables desde el sistema, solo ADMIN). */
public interface IConfiguracionFacturacionService {

    EstadoFirmaDTO estadoFirma();

    /** Sube la firma (.p12) con su clave; el API la valida y la guarda cifrada. */
    EstadoFirmaDTO guardarFirma(byte[] archivo, String nombreArchivo, String clave);

    void eliminarFirma();

    EstadoCorreoDTO estadoCorreo();

    /** clave vacia = conservar la ya guardada. */
    EstadoCorreoDTO guardarCorreo(String host, int puerto, String usuario, String clave, String remitente);

    void eliminarCorreo();

    void probarCorreo(String destino);
}
