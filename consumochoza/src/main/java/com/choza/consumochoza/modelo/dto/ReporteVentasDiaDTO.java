package com.choza.consumochoza.modelo.dto;

import java.time.LocalDate;
import java.util.List;

import lombok.Data;

@Data
public class ReporteVentasDiaDTO {

    private LocalDate fecha;
    private double totalVentas;
    private int numeroPedidos;
    private double ticketPromedio;
    private int totalProductos;
    /** Propinas cobradas ese dia: van aparte de las ventas. */
    private double totalPropinas;

    private List<PedidoDTO> pedidos;
    private List<ResumenProductoVentaDTO> productos;
    /** Ventas por seccion (categoria): restaurante, piscina, heladeria... */
    private List<ResumenSeccionVentaDTO> secciones;
}
