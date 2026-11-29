package com.choza.consumochoza.modelo.dto;

import lombok.Data;

/** Linea de una factura con lo que aun se puede acreditar. */
@Data
public class LineaNotaCreditoDTO {

    private int indice;
    private String descripcion;
    private int cantidad;
    private int acreditado;
    private int disponible;
    private double precioConIva;
}
