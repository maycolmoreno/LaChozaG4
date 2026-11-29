package com.choza.consumochoza.modelo.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/** Base e IVA de una cuenta (los precios ya incluyen IVA), un renglon por tarifa. */
@Data
public class DesgloseIvaDTO {

    private List<Linea> lineas = new ArrayList<>();
    private double subtotalSinIva;
    private double totalIva;
    private double total;

    @Data
    public static class Linea {
        private double tarifa;
        private double base;
        private double iva;
        private double total;
    }
}
