package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CancelarPedidoRequestDTO {

	@NotBlank(message = "Indica el motivo de la cancelación")
	@Size(max = 200, message = "El motivo no debe superar 200 caracteres")
	private String motivo;
}
