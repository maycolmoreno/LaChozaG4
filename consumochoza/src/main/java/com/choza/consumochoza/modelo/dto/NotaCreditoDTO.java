package com.choza.consumochoza.modelo.dto;

import java.time.LocalDateTime;

import lombok.Data;

/** Nota de credito electronica tal como la devuelve el API. */
@Data
public class NotaCreditoDTO {

    private int idnota;
    private int idfactura;
    /** Factura que se acredita (001-001-000000007). */
    private String numeroFactura;
    /** 001-001-000000003 */
    private String numero;
    private String claveAcceso;
    /** PENDIENTE, ENVIADA, AUTORIZADA, RECHAZADA o ERROR */
    private String estado;
    /** 1 = pruebas, 2 = produccion */
    private int ambiente;
    private LocalDateTime fechaEmision;
    private String motivo;
    private double subtotal;
    private double iva;
    private double total;
    private String numeroAutorizacion;
    private LocalDateTime fechaAutorizacion;
    private String mensajes;
    private String usuario;
    private LocalDateTime correoEnviado;
    private String correoError;

    /** Esta autorizada y se puede enviar (o reenviar) al cliente por correo. */
    public boolean isEnviable() {
        return "AUTORIZADA".equals(estado);
    }

    /** Se puede volver a intentar (no llego al SRI o falta su autorizacion). */
    public boolean isReintentable() {
        return "ERROR".equals(estado) || "ENVIADA".equals(estado) || "PENDIENTE".equals(estado);
    }
}
