package com.choza.consumochoza.modelo.dto;

import lombok.Data;

@Data
public class ResumenSeccionVentaDTO {

    private int idCategoria;
    private String nombreSeccion;
    private int cantidadVendida;
    private double totalVendido;
}
