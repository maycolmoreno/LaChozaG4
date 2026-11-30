package com.choza.consumochoza.modelo.dto;

import java.time.LocalDateTime;

import lombok.Data;

/** Factura electronica tal como la devuelve el API. */
@Data
public class FacturaDTO {

    private int idfactura;
    private int idcuenta;
    /** 001-001-000000123 */
    private String numero;
    private String claveAcceso;
    /** PENDIENTE, ENVIADA, AUTORIZADA, RECHAZADA o ERROR */
    private String estado;
    /** 1 = pruebas, 2 = produccion */
    private int ambiente;
    private LocalDateTime fechaEmision;
    private String identificacion;
    private String razonSocial;
    private String email;
    private double subtotal;
    private double iva;
    private double total;
    private String numeroAutorizacion;
    private LocalDateTime fechaAutorizacion;
    private String mensajes;
    private String usuario;
    /** Cuando se envio la factura por correo al cliente (null si no). */
    private LocalDateTime correoEnviado;
    /** Motivo del ultimo envio fallido. */
    private String correoError;

    /** Esta autorizada y se puede enviar (o reenviar) al cliente por correo. */
    public boolean isEnviable() {
        return "AUTORIZADA".equals(estado);
    }

    /** Se puede acreditar: autorizada y a un cliente identificado (el SRI no permite notas a consumidor final). */
    public boolean isAcreditable() {
        return isEnviable() && !"9999999999999".equals(identificacion);
    }

    /** Se puede volver a intentar (no llego al SRI o falta su autorizacion). */
    public boolean isReintentable() {
        return "ERROR".equals(estado) || "ENVIADA".equals(estado) || "PENDIENTE".equals(estado);
    }
}
