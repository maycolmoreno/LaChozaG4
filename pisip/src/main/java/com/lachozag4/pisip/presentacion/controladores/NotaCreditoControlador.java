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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.INotaCreditoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.INotaCreditoUseCase.ItemAcreditar;
import com.lachozag4.pisip.dominio.entidades.NotaCredito;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.LineaDisponible;
import com.lachozag4.pisip.infraestructura.seguridad.Roles;
import com.lachozag4.pisip.presentacion.dto.request.CorreoRequestDTO;
import com.lachozag4.pisip.presentacion.dto.request.NotaCreditoRequestDTO;
import com.lachozag4.pisip.presentacion.dto.response.NotaCreditoResponseDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Notas de credito electronicas (SRI). Solo ADMIN y CAJERO. */
@RestController
@RequiredArgsConstructor
public class NotaCreditoControlador {

	private final INotaCreditoUseCase notaCreditoUseCase;

	/** Lo que queda por acreditar de cada linea de la factura. */
	@GetMapping("/api/facturas/{id:\\d+}/lineas-nc")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<List<LineaDisponible>> lineas(@PathVariable("id") int idfactura) {
		return ResponseEntity.ok(notaCreditoUseCase.lineasDisponibles(idfactura));
	}

	/** Emite la nota de credito de una factura autorizada (total o por lineas). */
	@PostMapping("/api/facturas/{id:\\d+}/nota-credito")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<NotaCreditoResponseDTO> emitir(@PathVariable("id") int idfactura,
			@Valid @RequestBody NotaCreditoRequestDTO r, Authentication auth) {
		List<ItemAcreditar> items = r.getItems() == null ? List.of()
				: r.getItems().stream().map(i -> new ItemAcreditar(i.getLinea(), i.getCantidad())).toList();
		return ResponseEntity.ok(aDto(notaCreditoUseCase.emitir(idfactura, items, r.getMotivo(),
				auth != null ? auth.getName() : null)));
	}

	@GetMapping("/api/facturas/{id:\\d+}/notas-credito")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<List<NotaCreditoResponseDTO>> deFactura(@PathVariable("id") int idfactura) {
		return ResponseEntity.ok(notaCreditoUseCase.listarPorFactura(idfactura).stream().map(this::aDto).toList());
	}

	/** GET /api/notas-credito?fecha=yyyy-MM-dd (por defecto hoy). */
	@GetMapping("/api/notas-credito")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<List<NotaCreditoResponseDTO>> listar(
			@RequestParam(value = "fecha", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
		return ResponseEntity.ok(notaCreditoUseCase.listarPorFecha(fecha != null ? fecha : LocalDate.now()).stream()
				.map(this::aDto).toList());
	}

	@GetMapping("/api/notas-credito/{id:\\d+}")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<NotaCreditoResponseDTO> obtener(@PathVariable("id") int id) {
		return ResponseEntity.ok(aDto(notaCreditoUseCase.obtener(id)));
	}

	@PostMapping("/api/notas-credito/{id:\\d+}/reintentar")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<NotaCreditoResponseDTO> reintentar(@PathVariable("id") int id) {
		return ResponseEntity.ok(aDto(notaCreditoUseCase.reintentar(id)));
	}

	@PostMapping("/api/notas-credito/{id:\\d+}/enviar-correo")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<NotaCreditoResponseDTO> enviarCorreo(@PathVariable("id") int id,
			@Valid @RequestBody(required = false) CorreoRequestDTO r) {
		return ResponseEntity.ok(aDto(notaCreditoUseCase.enviarPorCorreo(id, r == null ? null : r.getCorreo())));
	}

	/** XML firmado de la nota de credito. */
	@GetMapping(value = "/api/notas-credito/{id:\\d+}/xml", produces = MediaType.APPLICATION_XML_VALUE)
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<String> xml(@PathVariable("id") int id) {
		return ResponseEntity.ok(notaCreditoUseCase.obtener(id).xml());
	}

	/** Nota de credito imprimible (RIDE) en PDF. */
	@GetMapping(value = "/api/notas-credito/{id:\\d+}/ride.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<byte[]> ridePdf(@PathVariable("id") int id) {
		NotaCredito n = notaCreditoUseCase.obtener(id);
		return ResponseEntity.ok()
				.header("Content-Disposition", "inline; filename=\"nota-credito-" + n.numero() + ".pdf\"")
				.body(notaCreditoUseCase.generarRide(id));
	}

	private NotaCreditoResponseDTO aDto(NotaCredito n) {
		var d = new NotaCreditoResponseDTO();
		d.setIdnota(n.idnota());
		d.setIdfactura(n.idfactura());
		d.setNumeroFactura(n.numeroFactura());
		d.setNumero(n.numero());
		d.setClaveAcceso(n.claveAcceso());
		d.setEstado(n.estado());
		d.setAmbiente(n.ambiente());
		d.setFechaEmision(n.fechaEmision());
		d.setMotivo(n.motivo());
		d.setSubtotal(n.subtotal());
		d.setIva(n.iva());
		d.setTotal(n.total());
		d.setNumeroAutorizacion(n.numeroAutorizacion());
		d.setFechaAutorizacion(n.fechaAutorizacion());
		d.setMensajes(n.mensajes());
		d.setUsuario(n.usuario());
		d.setCorreoEnviado(n.correoEnviado());
		d.setCorreoError(n.correoError());
		return d;
	}
}
