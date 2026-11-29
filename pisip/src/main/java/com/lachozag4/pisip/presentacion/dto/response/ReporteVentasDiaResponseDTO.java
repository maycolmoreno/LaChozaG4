package com.lachozag4.pisip.presentacion.dto.response;

import java.time.LocalDate;
import java.util.List;

import lombok.Data;

@Data
public class ReporteVentasDiaResponseDTO {

    private LocalDate fecha;
    private double totalVentas;
    private int numeroPedidos;
    private double ticketPromedio;
    private double totalEfectivo;
    /** Propinas cobradas ese dia (no forman parte de las ventas). */
    private double totalPropinas;
    private double totalTarjeta;
    private double totalTransferencias;
    private double totalOtros;
    private int totalProductos;

    private List<PedidoResponseDTO> pedidos;
    private List<ResumenProductoVentaDTO> productos;
    /** Ventas por seccion (categoria): restaurante, piscina, heladeria... */
    private List<ResumenSeccionVentaDTO> secciones;
}
