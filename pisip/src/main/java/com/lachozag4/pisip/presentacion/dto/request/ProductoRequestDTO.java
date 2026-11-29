package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProductoRequestDTO {

	private int idproducto;
	@NotBlank(message = "El nombre es obligatorio")
	@Size(max = 200, message = "El nombre no debe superar 200 caracteres")
	private String nombre;
	@DecimalMin(value = "0.01", message = "El precio debe ser mayor a 0")
	@DecimalMax(value = "99.99", message = "El precio es demasiado alto")
	private double precio;
	@Min(value = 0, message = "El stock no puede ser negativo")
	@Max(value = 50, message = "Máximo debe ser 50 productos")
	private int stockActual;
	@Size(max = 500, message = "La descripción no debe superar 500 caracteres")
	private String descripcion;
	@Size(max = 500, message = "La URL de imagen no debe superar 500 caracteres")
	private String imagenUrl;
	@Size(max = 500, message = "La URL de thumbnail no debe superar 500 caracteres")
	private String thumbnailUrl;
	private boolean estado;
	/** false = servicio sin inventario (ej. ingreso a piscina). Por defecto true. */
	private boolean controlaStock = true;

	/** Porcentaje de IVA que ya incluye el precio. */
	@jakarta.validation.constraints.DecimalMin(value = "0", message = "La tarifa de IVA no puede ser negativa")
	@jakarta.validation.constraints.DecimalMax(value = "100", message = "La tarifa de IVA no puede superar 100")
	private double tarifaIva = 15.0;

	@Min(value = 1, message = "La categoría es obligatoria")
	private int categoriaId;

}
