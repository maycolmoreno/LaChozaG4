package com.choza.consumochoza.modelo.dto;

import lombok.Data;

/** Linea de una cuenta con las unidades que aun faltan por pagar (division por productos). */
@Data
public class ItemPendienteDTO {

    private int iddetalle;
    private int idpedido;
    private String producto;
    private int cantidad;
    private int pagado;
    private int pendiente;
    private double precioUnitario;
}
