package com.lachozag4.pisip.presentacion.dto.response;

import lombok.Data;

@Data
public class ResumenSeccionVentaDTO {

    private int idCategoria;
    private String nombreSeccion;
    private int cantidadVendida;
    private double totalVendido;
}
