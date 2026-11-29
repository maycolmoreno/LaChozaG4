package com.choza.consumochoza.modelo.dto;

import lombok.Data;

/** Ajustes del negocio de esta instalacion: lo que ve el cliente (nombre, logo, moneda, textos del comprobante). */
@Data
public class NegocioDTO {

    public static final String LOGO_NEUTRO = "/assets/images/favicon.svg";

    private String nombre = "Sistema POS";
    private String tipo = "Restaurante";
    private String logoUrl;
    private String simboloMoneda = "$";
    private String pieComprobante;
    private String ruc;
    private String razonSocial;
    private String direccionMatriz;
    private String establecimiento = "001";
    private String puntoEmision = "001";
    private String leyendaRegimen = "Contribuyente Régimen RIMPE";
    /** 1 = pruebas, 2 = producción (códigos del SRI). */
    private int ambiente = 1;

    /** Logo a mostrar: el configurado o uno neutro si no hay. */
    public String getLogo() {
        return logoUrl == null || logoUrl.isBlank() ? LOGO_NEUTRO : logoUrl;
    }
}
