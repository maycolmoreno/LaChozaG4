package com.choza.consumochoza.modelo.dto;

import lombok.Data;

@Data
public class ProductoDTO {
    private int idproducto;
    private String nombre;
    private double precio;
    private int stockActual;
    private String descripcion;
    private String imagenUrl;
    private String thumbnailUrl;
    private boolean estado;
    private int categoriaId;
    /** false = servicio sin inventario ni preparacion (p. ej. entrada a la piscina). */
    private boolean controlaStock = true;

    /** Porcentaje de IVA que ya incluye el precio. */
    private double tarifaIva = 15.0;
}
