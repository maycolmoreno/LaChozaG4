package com.lachozag4.pisip.presentacion.dto.request;

import java.util.ArrayList;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Datos para emitir una nota de credito. Sin items se acredita todo lo que falte de la factura. */
@Data
public class NotaCreditoRequestDTO {

	@NotBlank(message = "El motivo es obligatorio")
	@Size(max = 300, message = "El motivo no puede pasar de 300 caracteres")
	private String motivo;

	private List<Item> items = new ArrayList<>();

	@Data
	public static class Item {
		/** Numero de linea de la factura (desde 1). */
		private int linea;
		private int cantidad;
	}
}
