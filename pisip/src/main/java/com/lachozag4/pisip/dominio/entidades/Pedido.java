package com.lachozag4.pisip.dominio.entidades;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

public class Pedido implements Serializable {

	private static final long serialVersionUID = 1L;

	// Constantes de estado del pedido
	public static final String ESTADO_PENDIENTE = "PENDIENTE";
	public static final String ESTADO_EN_COCINA = "EN_COCINA";
	public static final String ESTADO_EN_BAR = "EN_BAR";
	public static final String ESTADO_LISTO_PARA_ENTREGA = "LISTO_PARA_ENTREGA";
	public static final String ESTADO_COMPLETADO = "COMPLETADO";
	public static final String ESTADO_CANCELADO = "CANCELADO";

	private static final java.util.Map<String, java.util.Set<String>> TRANSICIONES_PERMITIDAS = java.util.Map.of(
			ESTADO_PENDIENTE, java.util.Set.of(ESTADO_EN_COCINA, ESTADO_EN_BAR, ESTADO_CANCELADO),
			ESTADO_EN_COCINA, java.util.Set.of(ESTADO_LISTO_PARA_ENTREGA, ESTADO_CANCELADO),
			ESTADO_EN_BAR, java.util.Set.of(ESTADO_LISTO_PARA_ENTREGA, ESTADO_CANCELADO),
			ESTADO_LISTO_PARA_ENTREGA, java.util.Set.of(ESTADO_COMPLETADO, ESTADO_CANCELADO));

	private final int idpedido;
	private final LocalDateTime fecha;
	private final LocalDateTime fechaEnCocina;
	private final LocalDateTime fechaListoParaEntrega;
	private final LocalDateTime fechaEntregado;
	private final String estado;
	private final String observaciones;
	private Usuario fkUsuario;
	private Mesa fkMesa;
	private Cliente fkCliente;
	private Cuenta fkCuenta;
	private final List<PedidoDetalle> detalles;
	/** Cuando cocina termino su parte (null = pendiente o no aplica). */
	private final LocalDateTime fechaCocinaLista;
	/** Cuando la barra termino su parte (null = pendiente o no aplica). */
	private final LocalDateTime fechaBarLista;

	/** Constructor de compatibilidad: sin avance de cocina ni de barra. */
	public Pedido(int idpedido, LocalDateTime fecha, LocalDateTime fechaEnCocina,
			LocalDateTime fechaListoParaEntrega, LocalDateTime fechaEntregado, String estado,
			String observaciones, Usuario fkUsuario, Mesa fkMesa, Cliente fkCliente, Cuenta fkCuenta,
			List<PedidoDetalle> detalles) {
		this(idpedido, fecha, fechaEnCocina, fechaListoParaEntrega, fechaEntregado, estado, observaciones, fkUsuario,
				fkMesa, fkCliente, fkCuenta, detalles, null, null);
	}

	@Default
	public Pedido(int idpedido, LocalDateTime fecha, LocalDateTime fechaEnCocina,
			LocalDateTime fechaListoParaEntrega, LocalDateTime fechaEntregado, String estado,
			String observaciones, Usuario fkUsuario, Mesa fkMesa, Cliente fkCliente, Cuenta fkCuenta,
			List<PedidoDetalle> detalles, LocalDateTime fechaCocinaLista, LocalDateTime fechaBarLista) {
		this.idpedido = idpedido;
		this.fecha = fecha;
		this.fechaEnCocina = fechaEnCocina;
		this.fechaListoParaEntrega = fechaListoParaEntrega;
		this.fechaEntregado = fechaEntregado;
		this.estado = estado;
		this.observaciones = observaciones;
		this.fkUsuario = fkUsuario;
		this.fkMesa = fkMesa;
		this.fkCliente = fkCliente;
		this.fkCuenta = fkCuenta;
		this.detalles = detalles;
		this.fechaCocinaLista = fechaCocinaLista;
		this.fechaBarLista = fechaBarLista;
	}

	public int getIdpedido() {
		return idpedido;
	}

	public LocalDateTime getFecha() {
		return fecha;
	}

	public String getEstado() {
		return estado;
	}

	public LocalDateTime getFechaEnCocina() {
		return fechaEnCocina;
	}

	public LocalDateTime getFechaListoParaEntrega() {
		return fechaListoParaEntrega;
	}

	public LocalDateTime getFechaEntregado() {
		return fechaEntregado;
	}

	// ── Métodos de consulta de estado ──

	public boolean esPendiente() {
		return ESTADO_PENDIENTE.equals(estado);
	}

	public boolean estaEnCocina() {
		return ESTADO_EN_COCINA.equals(estado);
	}

	public boolean estaEnBar() {
		return ESTADO_EN_BAR.equals(estado);
	}

	public boolean esListoParaEntrega() {
		return ESTADO_LISTO_PARA_ENTREGA.equals(estado);
	}

	public boolean esCompletado() {
		return ESTADO_COMPLETADO.equals(estado);
	}

	public boolean esCancelado() {
		return ESTADO_CANCELADO.equals(estado);
	}

	public boolean esEstadoFinal() {
		return esCompletado() || esCancelado();
	}

	public boolean esActivo() {
		return esPendiente() || estaEnCocina() || estaEnBar() || esListoParaEntrega();
	}

	public boolean esEditable() {
		return esPendiente();
	}

	// ── Reglas de negocio de transición de estado ──

	/**
	 * Verifica si la transición de estado es válida según las reglas del dominio.
	 * PENDIENTE → EN_COCINA | CANCELADO
	 * EN_COCINA → LISTO_PARA_ENTREGA | CANCELADO
	 * LISTO_PARA_ENTREGA → COMPLETADO | CANCELADO
	 */
	public boolean puedeTransicionarA(String nuevoEstado) {
		if (estado == null || nuevoEstado == null)
			return false;
		var destinos = TRANSICIONES_PERMITIDAS.get(estado);
		return destinos != null && destinos.contains(nuevoEstado);
	}

	/**
	 * Crea una nueva instancia del pedido con el estado cambiado (inmutabilidad).
	 * Lanza IllegalStateException si la transición no es válida.
	 */
	public Pedido conEstado(String nuevoEstado) {
		if (!puedeTransicionarA(nuevoEstado)) {
			throw new IllegalStateException("Transición de estado no permitida: " + estado + " → " + nuevoEstado);
		}

		LocalDateTime ahora = LocalDateTime.now();
		LocalDateTime nuevaFechaEnCocina = fechaEnCocina;
		LocalDateTime nuevaFechaListoParaEntrega = fechaListoParaEntrega;
		LocalDateTime nuevaFechaEntregado = fechaEntregado;

		if ((ESTADO_EN_COCINA.equals(nuevoEstado) || ESTADO_EN_BAR.equals(nuevoEstado)) && nuevaFechaEnCocina == null) {
			nuevaFechaEnCocina = ahora;
		}
		if (ESTADO_LISTO_PARA_ENTREGA.equals(nuevoEstado)) {
			nuevaFechaListoParaEntrega = ahora;
			if (nuevaFechaEnCocina == null) {
				nuevaFechaEnCocina = ahora;
			}
		}
		if (ESTADO_COMPLETADO.equals(nuevoEstado)) {
			nuevaFechaEntregado = ahora;
			if (nuevaFechaListoParaEntrega == null) {
				nuevaFechaListoParaEntrega = ahora;
			}
			if (nuevaFechaEnCocina == null) {
				nuevaFechaEnCocina = ahora;
			}
		}

		return new Pedido(idpedido, fecha, nuevaFechaEnCocina, nuevaFechaListoParaEntrega, nuevaFechaEntregado,
				nuevoEstado, observaciones, fkUsuario, fkMesa, fkCliente, fkCuenta, detalles, fechaCocinaLista, fechaBarLista);
	}

	/**
	 * Crea una copia con estado PENDIENTE (para creación).
	 */
	public Pedido comoPendiente() {
		return new Pedido(idpedido, fecha, fechaEnCocina, fechaListoParaEntrega, fechaEntregado, ESTADO_PENDIENTE,
				observaciones, fkUsuario, fkMesa, fkCliente, fkCuenta, detalles, fechaCocinaLista, fechaBarLista);
	}

	/**
	 * Crea una copia actualizando los datos del pedido pero manteniendo el estado
	 * actual.
	 */
	public Pedido conDatosActualizados(int id, LocalDateTime fecha, String observaciones, Usuario usuario, Mesa mesa,
			Cliente cliente, List<PedidoDetalle> detalles) {
		return new Pedido(id, fecha, fechaEnCocina, fechaListoParaEntrega, fechaEntregado, this.estado,
				observaciones, usuario, mesa, cliente, fkCuenta, detalles, fechaCocinaLista, fechaBarLista);
	}

	/**
	 * Crea una copia con el estado forzado, sin validar transiciones.
	 * Uso exclusivo al cerrar una cuenta (cajero finaliza el ciclo).
	 */
	public Pedido conEstadoForzado(String estadoForzado) {
		LocalDateTime ahora = LocalDateTime.now();
		LocalDateTime nuevaFechaEnCocina = fechaEnCocina;
		LocalDateTime nuevaFechaListoParaEntrega = fechaListoParaEntrega;
		LocalDateTime nuevaFechaEntregado = fechaEntregado;

		if ((ESTADO_EN_COCINA.equals(estadoForzado) || ESTADO_EN_BAR.equals(estadoForzado)) && nuevaFechaEnCocina == null) {
			nuevaFechaEnCocina = ahora;
		}
		if (ESTADO_LISTO_PARA_ENTREGA.equals(estadoForzado) && nuevaFechaListoParaEntrega == null) {
			nuevaFechaListoParaEntrega = ahora;
		}
		if (ESTADO_COMPLETADO.equals(estadoForzado) && nuevaFechaEntregado == null) {
			nuevaFechaEntregado = ahora;
		}

		return new Pedido(idpedido, fecha, nuevaFechaEnCocina, nuevaFechaListoParaEntrega, nuevaFechaEntregado,
				estadoForzado, observaciones, fkUsuario, fkMesa, fkCliente, fkCuenta, detalles, fechaCocinaLista, fechaBarLista);
	}

	/**
	 * Crea una copia asociando el pedido a la cuenta indicada.
	 */
	public Pedido conCuenta(Cuenta cuenta) {
		return new Pedido(idpedido, fecha, fechaEnCocina, fechaListoParaEntrega, fechaEntregado, estado,
				observaciones, fkUsuario, fkMesa, fkCliente, cuenta, detalles, fechaCocinaLista, fechaBarLista);
	}

	public LocalDateTime getFechaCocinaLista() {
		return fechaCocinaLista;
	}

	public LocalDateTime getFechaBarLista() {
		return fechaBarLista;
	}

	// ── Produccion por destino: cocina y barra ──

	public static final String DESTINO_COCINA = "COCINA";
	public static final String DESTINO_BAR = "BAR";

	/** Item que se prepara en cocina: no es de la categoria BAR ni un servicio sin preparacion. */
	private static boolean esItemDeCocina(PedidoDetalle d) {
		return d != null && d.getProducto() != null && d.getProducto().isControlaStock()
				&& !d.getProducto().esDeBar();
	}

	private static boolean esItemDeBar(PedidoDetalle d) {
		return d != null && d.getProducto() != null && d.getProducto().esDeBar();
	}

	public boolean tieneItemsDeCocina() {
		return detalles != null && detalles.stream().anyMatch(Pedido::esItemDeCocina);
	}

	public boolean tieneItemsDeBar() {
		return detalles != null && detalles.stream().anyMatch(Pedido::esItemDeBar);
	}

	/**
	 * Estado al enviar a produccion: EN_BAR si solo hay items de barra; EN_COCINA en cualquier otro caso
	 * (con items de cocina, mixto, o sin items identificables).
	 */
	public String estadoDeProduccion() {
		return tieneItemsDeBar() && !tieneItemsDeCocina() ? ESTADO_EN_BAR : ESTADO_EN_COCINA;
	}

	/** COCINA, BAR, MIXTO o SIN_PRODUCCION (solo servicios). Informativo para los clientes. */
	public String destinoProduccion() {
		boolean cocina = tieneItemsDeCocina();
		boolean bar = tieneItemsDeBar();
		if (cocina && bar) {
			return "MIXTO";
		}
		if (bar) {
			return DESTINO_BAR;
		}
		return cocina ? DESTINO_COCINA : "SIN_PRODUCCION";
	}

	/** La parte de cocina esta terminada o no hay nada que preparar en cocina. */
	public boolean cocinaLista() {
		return !tieneItemsDeCocina() || fechaCocinaLista != null;
	}

	/** La parte de barra esta terminada o no hay nada que preparar en barra. */
	public boolean barLista() {
		return !tieneItemsDeBar() || fechaBarLista != null;
	}

	/** El pedido esta en produccion y cocina aun tiene trabajo pendiente. */
	public boolean pendienteEnCocina() {
		return (estaEnCocina() || estaEnBar()) && tieneItemsDeCocina() && !cocinaLista();
	}

	/** El pedido esta en produccion y la barra aun tiene trabajo pendiente. */
	public boolean pendienteEnBar() {
		return (estaEnCocina() || estaEnBar()) && tieneItemsDeBar() && !barLista();
	}

	private Pedido conPartes(LocalDateTime nuevaCocinaLista, LocalDateTime nuevaBarLista) {
		return new Pedido(idpedido, fecha, fechaEnCocina, fechaListoParaEntrega, fechaEntregado, estado, observaciones,
				fkUsuario, fkMesa, fkCliente, fkCuenta, detalles, nuevaCocinaLista, nuevaBarLista);
	}

	/**
	 * Marca como terminada la parte del destino indicado (COCINA o BAR). Cuando todas las partes
	 * del pedido estan listas, pasa a LISTO_PARA_ENTREGA; si falta alguna, sigue en produccion.
	 */
	public Pedido conParteLista(String destino) {
		if (!estaEnCocina() && !estaEnBar()) {
			throw new IllegalStateException("Solo un pedido en produccion puede marcarse como listo. Estado: " + estado);
		}
		LocalDateTime ahora = LocalDateTime.now();
		Pedido actualizado;
		if (DESTINO_COCINA.equals(destino)) {
			if (!tieneItemsDeCocina()) {
				throw new IllegalStateException("El pedido no tiene items para preparar en cocina");
			}
			actualizado = conPartes(fechaCocinaLista != null ? fechaCocinaLista : ahora, fechaBarLista);
		} else if (DESTINO_BAR.equals(destino)) {
			if (!tieneItemsDeBar()) {
				throw new IllegalStateException("El pedido no tiene items para preparar en la barra");
			}
			actualizado = conPartes(fechaCocinaLista, fechaBarLista != null ? fechaBarLista : ahora);
		} else {
			throw new IllegalArgumentException("Destino no valido: " + destino);
		}
		return actualizado.cocinaLista() && actualizado.barLista()
				? actualizado.conEstado(ESTADO_LISTO_PARA_ENTREGA)
				: actualizado;
	}

	/**
	 * Devuelve un pedido en produccion a PENDIENTE para que el camarero lo corrija (por ejemplo, falta un
	 * ingrediente). Se limpian las marcas de avance: al reenviarse, cocina y barra empiezan de nuevo, porque
	 * el contenido puede haber cambiado. No pasa por el mapa de transiciones: es una devolucion, no un avance.
	 */
	public Pedido devolverAPendiente() {
		if (!estaEnCocina() && !estaEnBar()) {
			throw new IllegalStateException("Solo se puede devolver un pedido que esta en cocina o barra. Estado: " + estado);
		}
		return new Pedido(idpedido, fecha, null, null, null, ESTADO_PENDIENTE, observaciones, fkUsuario, fkMesa,
				fkCliente, fkCuenta, detalles, null, null);
	}

	/** Marca todas las partes pendientes como terminadas (uso del ADMIN) y deja el pedido listo. */
	public Pedido conTodoLista() {
		if (!estaEnCocina() && !estaEnBar()) {
			throw new IllegalStateException("Solo un pedido en produccion puede marcarse como listo. Estado: " + estado);
		}
		LocalDateTime ahora = LocalDateTime.now();
		return conPartes(tieneItemsDeCocina() && fechaCocinaLista == null ? ahora : fechaCocinaLista,
				tieneItemsDeBar() && fechaBarLista == null ? ahora : fechaBarLista)
				.conEstado(ESTADO_LISTO_PARA_ENTREGA);
	}

	public String getObservaciones() {
		return observaciones;
	}

	public Usuario getFkUsuario() {
		return fkUsuario;
	}

	public void setFkUsuario(Usuario fkUsuario) {
		this.fkUsuario = fkUsuario;
	}

	public Mesa getFkMesa() {
		return fkMesa;
	}

	public void setFkMesa(Mesa fkMesa) {
		this.fkMesa = fkMesa;
	}

	public Cliente getFkCliente() {
		return fkCliente;
	}

	public void setFkCliente(Cliente fkCliente) {
		this.fkCliente = fkCliente;
	}

	public Cuenta getFkCuenta() {
		return fkCuenta;
	}

	public void setFkCuenta(Cuenta fkCuenta) {
		this.fkCuenta = fkCuenta;
	}

	public List<PedidoDetalle> getDetalles() {
		return detalles;
	}

	@Override
	public String toString() {
		return "Pedido{" + "idpedido=" + idpedido + ", fecha=" + fecha + ", fechaEnCocina=" + fechaEnCocina
				+ ", fechaListoParaEntrega=" + fechaListoParaEntrega + ", fechaEntregado=" + fechaEntregado
				+ ", estado=" + estado + ", observaciones='" + observaciones + '\'' + ", usuario=" + fkUsuario
				+ ", mesa=" + fkMesa + ", fkCliente=" + fkCliente + ", detalles=" + detalles + '}';
	}

}
