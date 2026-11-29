package com.lachozag4.pisip.presentacion.controladores;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IFacturaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IFacturaUseCase.DatosComprador;
import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.infraestructura.seguridad.Roles;
import com.lachozag4.pisip.presentacion.dto.request.FacturaRequestDTO;
import com.lachozag4.pisip.presentacion.dto.response.FacturaResponseDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Facturacion electronica (SRI). Solo ADMIN y CAJERO. */
@RestController
@RequiredArgsConstructor
public class FacturaControlador {

	private final IFacturaUseCase facturaUseCase;

	/** POST /api/cuentas/{idCuenta}/factura: emite la factura de una cuenta cobrada. */
	@PostMapping("/api/cuentas/{idCuenta:\\d+}/factura")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<FacturaResponseDTO> facturar(@PathVariable("idCuenta") int idcuenta,
			@Valid @RequestBody(required = false) FacturaRequestDTO r, Authentication auth) {
		var datos = r == null ? new DatosComprador(null, null, null, null, null)
				: new DatosComprador(r.getIdentificacion(), r.getRazonSocial(), r.getEmail(), r.getDireccion(),
						r.getTelefono());
		return ResponseEntity.ok(aDto(facturaUseCase.facturarCuenta(idcuenta, datos, auth != null ? auth.getName() : null)));
	}

	/** GET /api/facturas?fecha=yyyy-MM-dd (por defecto hoy). */
	@GetMapping("/api/facturas")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<List<FacturaResponseDTO>> listar(
			@RequestParam(value = "fecha", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
		return ResponseEntity.ok(
				facturaUseCase.listarPorFecha(fecha != null ? fecha : LocalDate.now()).stream().map(this::aDto).toList());
	}

	@GetMapping("/api/facturas/{id:\\d+}")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<FacturaResponseDTO> obtener(@PathVariable("id") int id) {
		return ResponseEntity.ok(aDto(facturaUseCase.obtener(id)));
	}

	/** Factura mas reciente de una cuenta (204 si no tiene). */
	@GetMapping("/api/facturas/por-cuenta/{idCuenta:\\d+}")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<FacturaResponseDTO> deCuenta(@PathVariable("idCuenta") int idcuenta) {
		Factura f = facturaUseCase.obtenerDeCuenta(idcuenta);
		return f == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(aDto(f));
	}

	@PostMapping("/api/facturas/{id:\\d+}/reintentar")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<FacturaResponseDTO> reintentar(@PathVariable("id") int id) {
		return ResponseEntity.ok(aDto(facturaUseCase.reintentar(id)));
	}

	/** XML firmado de la factura. */
	@GetMapping(value = "/api/facturas/{id:\\d+}/xml", produces = MediaType.APPLICATION_XML_VALUE)
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<String> xml(@PathVariable("id") int id) {
		return ResponseEntity.ok(facturaUseCase.obtener(id).xml());
	}

	private FacturaResponseDTO aDto(Factura f) {
		var d = new FacturaResponseDTO();
		d.setIdfactura(f.idfactura());
		d.setIdcuenta(f.idcuenta());
		d.setNumero(f.numero());
		d.setClaveAcceso(f.claveAcceso());
		d.setEstado(f.estado());
		d.setAmbiente(f.ambiente());
		d.setFechaEmision(f.fechaEmision());
		d.setIdentificacion(f.identificacion());
		d.setRazonSocial(f.razonSocial());
		d.setEmail(f.email());
		d.setSubtotal(f.subtotal());
		d.setIva(f.iva());
		d.setTotal(f.total());
		d.setNumeroAutorizacion(f.numeroAutorizacion());
		d.setFechaAutorizacion(f.fechaAutorizacion());
		d.setMensajes(f.mensajes());
		d.setUsuario(f.usuario());
		return d;
	}
}
