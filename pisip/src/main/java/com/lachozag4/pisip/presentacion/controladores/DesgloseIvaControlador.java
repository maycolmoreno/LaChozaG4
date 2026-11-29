package com.lachozag4.pisip.presentacion.controladores;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IDesgloseIvaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.resultado.DesgloseIvaResultado;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(value = "/api/cuentas/{idCuenta:\\d+}/iva", produces = "application/json")
@RequiredArgsConstructor
public class DesgloseIvaControlador {

	private final IDesgloseIvaUseCase desgloseIvaUseCase;

	/** GET /api/cuentas/{idCuenta}/iva: base e IVA por tarifa (los precios ya incluyen IVA). */
	@GetMapping
	public ResponseEntity<DesgloseIvaResultado> obtener(@PathVariable("idCuenta") int idcuenta) {
		return ResponseEntity.ok(desgloseIvaUseCase.obtener(idcuenta));
	}
}
