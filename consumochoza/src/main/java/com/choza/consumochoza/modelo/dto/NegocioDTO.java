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

    /** Logo a mostrar: el configurado o uno neutro si no hay. */
    public String getLogo() {
        return logoUrl == null || logoUrl.isBlank() ? LOGO_NEUTRO : logoUrl;
    }
}
