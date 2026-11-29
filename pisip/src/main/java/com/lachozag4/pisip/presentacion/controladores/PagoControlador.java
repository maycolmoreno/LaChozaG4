package com.lachozag4.pisip.presentacion.controladores;

import java.net.URI;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPagoUseCase;
import com.lachozag4.pisip.aplicacion.servicios.ComprobanteService;
import com.lachozag4.pisip.dominio.servicios.IDropboxService;
import com.lachozag4.pisip.infraestructura.seguridad.Roles;
import com.lachozag4.pisip.presentacion.dto.request.PagoRequestDTO;
import com.lachozag4.pisip.presentacion.dto.response.ComprobanteResponseDTO;
import com.lachozag4.pisip.presentacion.dto.response.DropboxEstadoResponseDTO;
import com.lachozag4.pisip.presentacion.dto.response.PagoResponseDTO;
import com.lachozag4.pisip.presentacion.dto.response.SaldoCuentaResponseDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(value = "/api/cuentas/{idCuenta:\\d+}/pagos", produces = "application/json")
@RequiredArgsConstructor
public class PagoControlador {

	private final IPagoUseCase      pagoUseCase;
	private final ComprobanteService comprobanteService;

	@PostMapping(consumes = "application/json")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<PagoResponseDTO> registrarPago(@PathVariable("idCuenta") int idcuenta,
			@Valid @RequestBody PagoRequestDTO request) {
		var items = request.getItems();
		var pago = (items != null && !items.isEmpty())
				? pagoUseCase.registrarPagoPorItems(idcuenta,
						items.stream().map(i -> new com.lachozag4.pisip.aplicacion.casosuso.entradas.ItemPagoSolicitado(
								i.getIddetalle(), i.getCantidad())).toList(),
						request.getPropina(), request.getMetodo(), request.getReferencia(), request.getUsuario())
				: pagoUseCase.registrarPago(idcuenta, request.getMonto(), request.getPropina(), request.getMetodo(),
						request.getReferencia(), request.getUsuario());
		var response = toResponse(pago);
		return ResponseEntity.created(URI.create("/api/cuentas/" + idcuenta + "/pagos/" + response.getIdpago()))
				.body(response);
	}

	/**
	 * GET /api/cuentas/{idCuenta}/pagos/items-pendientes
	 * Lineas de la cuenta con las unidades que aun faltan por pagar (para dividir la cuenta por productos).
	 */
	@GetMapping("/items-pendientes")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<java.util.List<com.lachozag4.pisip.presentacion.dto.response.ItemPendienteResponseDTO>> itemsPendientes(
			@PathVariable("idCuenta") int idcuenta) {
		var lista = pagoUseCase.listarItemsPendientes(idcuenta).stream().map(i -> {
			var dto = new com.lachozag4.pisip.presentacion.dto.response.ItemPendienteResponseDTO();
			dto.setIddetalle(i.iddetalle());
			dto.setIdpedido(i.idpedido());
			dto.setProducto(i.producto());
			dto.setCantidad(i.cantidad());
			dto.setPagado(i.pagado());
			dto.setPendiente(i.pendiente());
			dto.setPrecioUnitario(i.precioUnitario());
			return dto;
		}).toList();
		return ResponseEntity.ok(lista);
	}

	@PostMapping(value = "/con-comprobante", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<PagoResponseDTO> registrarPagoConComprobante(
			@PathVariable("idCuenta") int idcuenta,
			@RequestParam("monto") double monto,
			@RequestParam("metodo") String metodo,
			@RequestParam(value = "referencia", required = false) String referencia,
			@RequestParam("usuario") String usuario,
			@RequestParam("archivo") MultipartFile archivo) {

		var pago = pagoUseCase.registrarPagoConComprobante(idcuenta, monto, metodo, referencia, usuario, archivo);
		var response = toResponse(pago);
		return ResponseEntity
				.created(URI.create("/api/cuentas/" + idcuenta + "/pagos/" + response.getIdpago()))
				.body(response);
	}

	/**
	 * POST /api/cuentas/{idCuenta}/pagos/{idPago}/anular
	 * Anula un pago del turno de caja abierto (motivo obligatorio). Si la cuenta estaba pagada se reabre.
	 */
	@PostMapping(value = "/{idPago:\\d+}/anular", consumes = "application/json")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<PagoResponseDTO> anular(@PathVariable("idCuenta") int idcuenta,
			@PathVariable("idPago") int idpago,
			@Valid @RequestBody com.lachozag4.pisip.presentacion.dto.request.AnularPagoRequestDTO request,
			org.springframework.security.core.Authentication authentication) {
		var anulado = pagoUseCase.anularPago(idcuenta, idpago, request.getMotivo(), authentication.getName());
		return ResponseEntity.ok(toResponse(anulado));
	}

	@GetMapping
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<List<PagoResponseDTO>> listarPorCuenta(@PathVariable("idCuenta") int idcuenta) {
		var lista = pagoUseCase.listarPorCuenta(idcuenta).stream().map(this::toResponse).toList();
		return ResponseEntity.ok(lista);
	}

	@GetMapping("/resumen")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<SaldoCuentaResponseDTO> obtenerResumenCuenta(@PathVariable("idCuenta") int idcuenta) {
		SaldoCuentaResponseDTO dto = new SaldoCuentaResponseDTO();
		dto.setIdcuenta(idcuenta);
		dto.setTotalPagado(pagoUseCase.totalPagadoCuenta(idcuenta));
		dto.setSaldoPendiente(pagoUseCase.saldoPendienteCuenta(idcuenta));
		return ResponseEntity.ok(dto);
	}

	private PagoResponseDTO toResponse(com.lachozag4.pisip.dominio.entidades.Pago pago) {
		PagoResponseDTO dto = new PagoResponseDTO();
		dto.setIdpago(pago.getIdpago());
		dto.setFecha(pago.getFecha());
		dto.setMonto(pago.getMonto());
		dto.setPropina(pago.getPropina());
		dto.setMetodo(pago.getMetodo());
		dto.setReferencia(pago.getReferencia());
		dto.setUsuario(pago.getUsuario());
		dto.setIdcuenta(pago.getIdcuenta());
		dto.setIdcaja(pago.getIdcaja());
		dto.setAnulado(pago.isAnulado());
		dto.setFechaAnulacion(pago.getFechaAnulacion());
		dto.setUsuarioAnulacion(pago.getUsuarioAnulacion());
		dto.setMotivoAnulacion(pago.getMotivoAnulacion());
		dto.setTotalPagadoCuenta(pagoUseCase.totalPagadoCuenta(pago.getIdcuenta()));
		dto.setSaldoPendienteCuenta(pagoUseCase.saldoPendienteCuenta(pago.getIdcuenta()));
		return dto;
	}

	// ─── Comprobantes ────────────────────────────────────────────────────────────

	/**
	 * POST /api/cuentas/{idCuenta}/pagos/{idPago}/comprobante
	 * Adjunta la imagen del comprobante de transferencia al pago indicado.
	 */
	@PostMapping(value = "/{idPago:\\d+}/comprobante", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<ComprobanteResponseDTO> subirComprobante(
			@PathVariable("idCuenta") int idcuenta,
			@PathVariable("idPago")   int idpago,
			@RequestParam("archivo")  MultipartFile archivo,
			@RequestParam("usuario")  String usuario) {

		var comp = comprobanteService.subirComprobante(idpago, archivo, usuario);
		var dto  = toComprobanteResponse(comp);
		return ResponseEntity
				.created(URI.create("/api/cuentas/" + idcuenta + "/pagos/" + idpago + "/comprobante"))
				.body(dto);
	}

	/**
	 * GET /api/cuentas/{idCuenta}/pagos/{idPago}/comprobante
	 * Devuelve los metadatos del comprobante incluyendo la URL pública de Dropbox.
	 */
	@GetMapping("/{idPago:\\d+}/comprobante")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<ComprobanteResponseDTO> obtenerComprobante(
			@PathVariable("idCuenta") int idcuenta,
			@PathVariable("idPago")   int idpago) {

		var comp = comprobanteService.buscarPorPago(idpago);
		if (comp == null) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.ok(toComprobanteResponse(comp));
	}

	@GetMapping("/dropbox/estado")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<DropboxEstadoResponseDTO> obtenerEstadoDropbox(
			@PathVariable("idCuenta") int idcuenta) {

		var dto = new DropboxEstadoResponseDTO();
		try {
			comprobanteService.validarConexionDropbox();
			dto.setDisponible(true);
			dto.setMensaje("Dropbox disponible.");
			return ResponseEntity.ok(dto);
		} catch (IDropboxService.DropboxException ex) {
			dto.setDisponible(false);
			dto.setMensaje(ex.getMessage());
			return ResponseEntity.status(503).body(dto);
		}
	}

	/**
	 * DELETE /api/cuentas/{idCuenta}/pagos/{idPago}/comprobante
	 * Elimina el comprobante de Dropbox y de la base de datos.
	 * Solo ADMIN puede eliminar comprobantes ya registrados.
	 */
	@DeleteMapping("/{idPago:\\d+}/comprobante")
	@PreAuthorize(Roles.SOLO_ADMIN)
	public ResponseEntity<Void> eliminarComprobante(
			@PathVariable("idCuenta") int idcuenta,
			@PathVariable("idPago")   int idpago) {

		comprobanteService.eliminarComprobante(idpago);
		return ResponseEntity.noContent().build();
	}

	private ComprobanteResponseDTO toComprobanteResponse(com.lachozag4.pisip.dominio.entidades.ComprobantePago c) {
		ComprobanteResponseDTO dto = new ComprobanteResponseDTO();
		dto.setIdcomprobante(c.getIdcomprobante());
		dto.setIdpago(c.getIdpago());
		dto.setNombreArchivo(c.getNombreArchivo());
		// La URL que recibe MAUI es la URL directa de Dropbox para visualizar la imagen
		dto.setUrlDescarga(c.getUrlDropbox() != null ? c.getUrlDropbox() : "");
		dto.setContentType(c.getContentType());
		dto.setTamano(c.getTamano());
		dto.setUsuarioRegistro(c.getUsuarioRegistro());
		dto.setFechaSubida(c.getFechaSubida());
		return dto;
	}
}
