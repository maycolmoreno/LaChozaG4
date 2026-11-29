package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.Min;
import lombok.Data;

/** Unidades de una linea de pedido que se pagan (division de la cuenta por productos). */
@Data
public class ItemPagoRequestDTO {

	private int iddetalle;

	@Min(value = 1, message = "La cantidad debe ser al menos 1")
	private int cantidad;
}
