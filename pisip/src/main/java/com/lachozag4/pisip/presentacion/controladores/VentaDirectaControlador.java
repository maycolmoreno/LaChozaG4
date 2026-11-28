package com.lachozag4.pisip.presentacion.controladores;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IClienteUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IProductoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IUsuarioUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IVentaDirectaUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.infraestructura.seguridad.Roles;
import com.lachozag4.pisip.presentacion.dto.request.VentaDirectaRequestDTO;
import com.lachozag4.pisip.presentacion.dto.response.PedidoResponseDTO;
import com.lachozag4.pisip.presentacion.mapeadores.IPedidoDtoMapper;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Venta directa de servicios (ingreso a piscina) cobrada en caja.
 * El usuario sale del token y el precio sale del producto (nunca del cliente).
 */
@RestController
@RequestMapping(value = "/api/ventas", produces = "application/json")
@RequiredArgsConstructor
public class VentaDirectaControlador {

	private final IVentaDirectaUseCase ventaUseCase;
	private final IUsuarioUseCase usuarioUseCase;
	private final IClienteUseCase clienteUseCase;
	private final IProductoUseCase productoUseCase;
	private final IPedidoDtoMapper responseMapper;

	@PostMapping(value = "/directa", consumes = "application/json")
	@PreAuthorize(Roles.ADMIN_CAJERO)
	public ResponseEntity<PedidoResponseDTO> registrar(@Valid @RequestBody VentaDirectaRequestDTO request,
			Authentication authentication) {
		var usuario = usuarioUseCase.buscarPorUsername(authentication.getName())
				.orElseThrow(() -> new NotFoundException("Usuario no encontrado: " + authentication.getName()));
		var cliente = request.getIdCliente() == null ? null : clienteUseCase.obtenerPorId(request.getIdCliente());

		var detalles = request.getItems().stream().map(item -> {
			var producto = productoUseCase.buscarPorId(item.getIdProducto());
			return new PedidoDetalle(0, producto, null, item.getCantidad(), producto.getPrecio());
		}).toList();

		var pedido = ventaUseCase.registrar(usuario, cliente, detalles, request.getMetodo(),
				request.getReferencia());
		var body = responseMapper.toResponseDTO(pedido);
		return ResponseEntity.created(URI.create("/api/pedidos/" + body.getIdpedido())).body(body);
	}
}
