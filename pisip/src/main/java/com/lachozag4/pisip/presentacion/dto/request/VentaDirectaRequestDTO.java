package com.lachozag4.pisip.presentacion.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Venta de servicios cobrada en caja (ej. ingreso a piscina). */
@Data
public class VentaDirectaRequestDTO {

	/** Opcional: null = consumidor final. */
	private Integer idCliente;

	@NotBlank(message = "El metodo de pago es obligatorio")
	private String metodo;

	@Size(max = 120, message = "La referencia no debe superar 120 caracteres")
	private String referencia;

	@NotNull(message = "La venta debe contener al menos un item")
	@Size(min = 1, message = "La venta debe contener al menos un item")
	@Valid
	private List<Item> items;

	@Data
	public static class Item {
		@Min(value = 1, message = "El ID del producto es obligatorio")
		private int idProducto;

		@Min(value = 1, message = "La cantidad debe ser al menos 1")
		private int cantidad;
	}
}
