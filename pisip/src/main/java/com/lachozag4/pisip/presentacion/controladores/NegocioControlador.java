package com.lachozag4.pisip.presentacion.controladores;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.INegocioUseCase;
import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.presentacion.dto.request.NegocioRequestDTO;
import com.lachozag4.pisip.presentacion.dto.response.NegocioResponseDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Ajustes del negocio. La lectura es publica (la necesitan el login y los comprobantes); editarlos es solo de ADMIN. */
@RestController
@RequestMapping("/api/negocio")
@RequiredArgsConstructor
public class NegocioControlador {

	private final INegocioUseCase negocioUseCase;

	@GetMapping
	public ResponseEntity<NegocioResponseDTO> obtener() {
		return ResponseEntity.ok(aDto(negocioUseCase.obtener()));
	}

	@PutMapping
	public ResponseEntity<NegocioResponseDTO> actualizar(@Valid @RequestBody NegocioRequestDTO r) {
		var negocio = negocioUseCase.actualizar(
				new Negocio(r.getNombre(), r.getTipo(), r.getLogoUrl(), r.getSimboloMoneda(), r.getPieComprobante(),
						r.getRuc(), r.getRazonSocial(), r.getDireccionMatriz(), r.getEstablecimiento(),
						r.getPuntoEmision(), r.getLeyendaRegimen(), r.getAmbiente()));
		return ResponseEntity.ok(aDto(negocio));
	}

	private static NegocioResponseDTO aDto(Negocio n) {
		return new NegocioResponseDTO(n.getNombre(), n.getTipo(), n.getLogoUrl(), n.getSimboloMoneda(),
				n.getPieComprobante(), n.getRuc(), n.getRazonSocial(), n.getDireccionMatriz(), n.getEstablecimiento(),
				n.getPuntoEmision(), n.getLeyendaRegimen(), n.getAmbiente());
	}
}
