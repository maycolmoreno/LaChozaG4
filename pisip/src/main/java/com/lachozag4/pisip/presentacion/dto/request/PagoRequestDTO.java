package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PagoRequestDTO {

	@DecimalMin(value = "0.01", inclusive = true, message = "El monto debe ser mayor a 0")
	private double monto;

	@NotBlank(message = "El método de pago es obligatorio")
	private String metodo;

	private String referencia;
	@DecimalMin(value = "0.0", inclusive = true, message = "La propina no puede ser negativa")
	@DecimalMax(value = "1000.0", inclusive = true, message = "La propina es demasiado alta")
	private double propina;
	/**
	 * Opcional: unidades concretas que se pagan (cuenta dividida por productos). Si viene, el monto se calcula
	 * en el servidor como la suma de cantidad x precio de esas unidades.
	 */
	@jakarta.validation.Valid
	private java.util.List<ItemPagoRequestDTO> items;

	@NotBlank(message = "El usuario que registra el pago es obligatorio")
	private String usuario;
}
