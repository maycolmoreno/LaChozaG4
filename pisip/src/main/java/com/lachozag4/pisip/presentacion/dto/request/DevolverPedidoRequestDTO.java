package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DevolverPedidoRequestDTO {

	@NotBlank(message = "Indica el motivo por el que se devuelve el pedido")
	@Size(max = 200, message = "El motivo no debe superar 200 caracteres")
	private String motivo;
}
