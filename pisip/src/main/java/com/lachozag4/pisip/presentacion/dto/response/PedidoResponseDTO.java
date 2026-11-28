package com.lachozag4.pisip.presentacion.dto.response;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * DTO de respuesta para Pedido
 * 
 * CAMBIOS:
 * - ✅ Incluye lista de detalles
 * - ✅ Incluye objetos relacionados completos
 * - ✅ Campos calculados (total, cantidad productos)
 */
@Data
public class PedidoResponseDTO {
    
    private int idpedido;
    private LocalDateTime fecha;
    private LocalDateTime fechaEnCocina;
    private LocalDateTime fechaListoParaEntrega;
    private LocalDateTime fechaEntregado;
    /** Cuando cocina / barra terminaron su parte (null = pendiente o no aplica). */
    private LocalDateTime fechaCocinaLista;
    private LocalDateTime fechaBarLista;
    /** COCINA, BAR, MIXTO o SIN_PRODUCCION. */
    private String destino;
    private boolean cocinaLista;
    private boolean barLista;
    private String estado;
    private String observaciones;
    
    // Relaciones (expuestas al cliente como usuario/mesa/cliente)
    @JsonProperty("usuario")
    private UsuarioResponseDTO fkUsuario;

    @JsonProperty("mesa")
    private MesaResponseDTO fkMesa;

    @JsonProperty("cliente")
    private ClienteResponseDTO fkCliente;
    
    // ✅ Lista de detalles
    private List<PedidoDetalleResponseDTO> detalle;
    
    // ✅ Campos calculados
    private double subtotal;
    private double impuestos;
    private double total;
    private int cantidadProductos;
}