package com.lachozag4.pisip.presentacion.controladores;

import java.io.IOException;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IAjustesFacturacionUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IAjustesFacturacionUseCase.DatosCorreo;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IAjustesFacturacionUseCase.EstadoCorreo;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IAjustesFacturacionUseCase.EstadoFirma;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.infraestructura.seguridad.Roles;
import com.lachozag4.pisip.presentacion.dto.request.CorreoConfigRequestDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Firma electronica y correo de la facturacion. Solo ADMIN. Nunca devuelve el archivo ni las claves. */
@RestController
@RequiredArgsConstructor
public class ConfiguracionFacturacionControlador {

	private final IAjustesFacturacionUseCase ajustes;

	@GetMapping("/api/configuracion/firma")
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<EstadoFirma> estadoFirma() {
		return ResponseEntity.ok(ajustes.estadoFirma());
	}

	@PostMapping(value = "/api/configuracion/firma", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<EstadoFirma> guardarFirma(@RequestParam("archivo") MultipartFile archivo,
			@RequestParam("clave") String clave, Authentication auth) throws IOException {
		if (archivo == null || archivo.isEmpty())
			throw new BusinessException("Elige el archivo .p12 de tu firma electrónica");
		return ResponseEntity.ok(ajustes.guardarFirma(archivo.getBytes(), clave, auth != null ? auth.getName() : null));
	}

	@DeleteMapping("/api/configuracion/firma")
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<Void> eliminarFirma() {
		ajustes.eliminarFirma();
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/api/configuracion/correo")
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<EstadoCorreo> estadoCorreo() {
		return ResponseEntity.ok(ajustes.estadoCorreo());
	}

	@PutMapping("/api/configuracion/correo")
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<EstadoCorreo> guardarCorreo(@Valid @RequestBody CorreoConfigRequestDTO r, Authentication auth) {
		return ResponseEntity.ok(ajustes.guardarCorreo(
				new DatosCorreo(r.getHost(), r.getPuerto(), r.getUsuario(), r.getClave(), r.getRemitente()),
				auth != null ? auth.getName() : null));
	}

	@DeleteMapping("/api/configuracion/correo")
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<Void> eliminarCorreo() {
		ajustes.eliminarCorreo();
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/api/configuracion/correo/probar")
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<Map<String, String>> probarCorreo(@RequestBody Map<String, String> cuerpo) {
		ajustes.probarCorreo(cuerpo == null ? null : cuerpo.get("destino"));
		return ResponseEntity.ok(Map.of("mensaje", "Correo de prueba enviado"));
	}
}
