package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IFacturaUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.aplicacion.excepciones.SriNoDisponibleException;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.dominio.entidades.Pago;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IFacturaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.ClaveAcceso;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;
import com.lachozag4.pisip.dominio.servicios.IGeneradorRide;
import com.lachozag4.pisip.dominio.servicios.IServicioSri;
import com.lachozag4.pisip.dominio.servicios.XmlAutorizado;
import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.MensajeSri;
import com.lachozag4.pisip.dominio.servicios.IdentificacionEcuador;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Comprador;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Emisor;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.PagoFactura;

public class FacturaUseCaseImpl implements IFacturaUseCase {

	/** Una factura a consumidor final no puede pasar de este monto (regla del SRI). */
	static final double TOPE_CONSUMIDOR_FINAL = 50.00;
	private static final int INTENTOS_AUTORIZACION = 3;

	private final ICuentaRepositorio cuentaRepositorio;
	private final IPedidoRepositorio pedidoRepositorio;
	private final IPagoRepositorio pagoRepositorio;
	private final INegocioRepositorio negocioRepositorio;
	private final IFacturaRepositorio facturaRepositorio;
	private final IServicioSri sri;
	private final IEnviadorCorreo correo;
	private final IGeneradorRide ride;
	private final Duration pausaEntreConsultas;

	public FacturaUseCaseImpl(ICuentaRepositorio cuentaRepositorio, IPedidoRepositorio pedidoRepositorio,
			IPagoRepositorio pagoRepositorio, INegocioRepositorio negocioRepositorio,
			IFacturaRepositorio facturaRepositorio, IServicioSri sri, IEnviadorCorreo correo, IGeneradorRide ride,
			Duration pausaEntreConsultas) {
		this.cuentaRepositorio = cuentaRepositorio;
		this.pedidoRepositorio = pedidoRepositorio;
		this.pagoRepositorio = pagoRepositorio;
		this.negocioRepositorio = negocioRepositorio;
		this.facturaRepositorio = facturaRepositorio;
		this.sri = sri;
		this.correo = correo;
		this.ride = ride;
		this.pausaEntreConsultas = pausaEntreConsultas;
	}

	@Override
	public Factura facturarCuenta(int idcuenta, DatosComprador datos, String usuario) {
		Cuenta cuenta = cuentaRepositorio.buscarPorId(idcuenta)
				.orElseThrow(() -> new NotFoundException("Cuenta no encontrada con ID: " + idcuenta));
		if (!Cuenta.ESTADO_PAGADA.equals(cuenta.getEstado()))
			throw new BusinessException("Solo se factura una cuenta ya cobrada");

		for (Factura previa : facturaRepositorio.listarPorCuenta(idcuenta)) {
			if (!previa.vigente()) continue;
			if (Factura.AUTORIZADA.equals(previa.estado()))
				throw new BusinessException("Esta cuenta ya tiene la factura " + previa.numero() + " autorizada");
			throw new BusinessException("Esta cuenta ya tiene la factura " + previa.numero() + " en estado "
					+ previa.estado() + ". Reinténtala desde Facturas en lugar de crear otra");
		}

		Negocio negocio = negocioRepositorio.obtener();
		validarEmisor(negocio);
		if (!sri.firmaConfigurada())
			throw new BusinessException("Falta configurar la firma electrónica en el servidor "
					+ "(variables SRI_FIRMA_RUTA y SRI_FIRMA_CLAVE)");

		Comprador comprador = comprador(datos);
		FacturaCalculo.Resultado calculo = calcular(idcuenta);

		boolean consumidorFinal = "07".equals(comprador.tipoIdentificacion());
		if (consumidorFinal && calculo.importeTotal() > TOPE_CONSUMIDOR_FINAL)
			throw new BusinessException("Una factura a consumidor final no puede pasar de $"
					+ String.format(java.util.Locale.ROOT, "%.2f", TOPE_CONSUMIDOR_FINAL)
					+ ". Pide la cédula o el RUC del cliente");

		List<PagoFactura> pagos = pagos(idcuenta, calculo.importeTotal());

		int ambiente = negocio.getAmbiente();
		int secuencial = facturaRepositorio.siguienteSecuencial(ambiente, negocio.getEstablecimiento(),
				negocio.getPuntoEmision());
		LocalDate hoy = LocalDate.now();
		String clave = ClaveAcceso.generar(hoy, negocio.getRuc(), ambiente, negocio.getEstablecimiento(),
				negocio.getPuntoEmision(), secuencial, ClaveAcceso.codigoNumericoAleatorio());

		Emisor emisor = new Emisor(negocio.getRuc(), negocio.getRazonSocial(), negocio.getNombre(),
				negocio.getDireccionMatriz(), negocio.getEstablecimiento(), negocio.getPuntoEmision(),
				negocio.getLeyendaRegimen() != null && negocio.getLeyendaRegimen().toUpperCase().contains("RIMPE"));
		String xml = FacturaXmlBuilder.construir(emisor, comprador, clave, ambiente, secuencial, hoy, calculo, pagos);

		String firmado;
		try {
			firmado = sri.firmar(xml);
		} catch (IllegalStateException e) {
			throw new BusinessException(e.getMessage());
		}

		Factura factura = facturaRepositorio.guardar(new Factura(0, idcuenta, negocio.getEstablecimiento(),
				negocio.getPuntoEmision(), secuencial, clave, ambiente, Factura.PENDIENTE, LocalDateTime.now(),
				comprador.tipoIdentificacion(), comprador.identificacion(), comprador.razonSocial(), comprador.email(),
				comprador.direccion(), calculo.totalSinImpuestos(), calculo.totalIva(), calculo.importeTotal(), firmado,
				null, null, null, usuario, null, null));
		return procesar(factura);
	}

	@Override
	public Factura reintentar(int idfactura) {
		Factura f = obtener(idfactura);
		switch (f.estado()) {
			case Factura.AUTORIZADA -> throw new BusinessException("La factura ya está autorizada");
			case Factura.RECHAZADA -> throw new BusinessException(
					"El SRI rechazó esta factura. Corrige el motivo y emite una nueva desde la cuenta");
			case Factura.ENVIADA -> {
				return consultar(f);
			}
			default -> {
				return procesar(f);
			}
		}
	}

	@Override
	public Factura obtener(int idfactura) {
		return facturaRepositorio.buscarPorId(idfactura)
				.orElseThrow(() -> new NotFoundException("Factura no encontrada con ID: " + idfactura));
	}

	@Override
	public byte[] generarRide(int idfactura) {
		return ride.generarPdf(obtener(idfactura));
	}

	@Override
	public Factura enviarPorCorreo(int idfactura, String correoDestino) {
		Factura f = obtener(idfactura);
		if (!Factura.AUTORIZADA.equals(f.estado()))
			throw new BusinessException("Solo se envía por correo una factura autorizada por el SRI");

		String destino = correoDestino != null && !correoDestino.isBlank() ? correoDestino.trim()
				: (f.email() == null ? "" : f.email().trim());
		if (destino.isEmpty())
			throw new BusinessException("Escribe el correo del cliente para enviarle la factura");
		if (!destino.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
			throw new BusinessException("El correo del cliente no es válido");
		if (!correo.configurado())
			throw new BusinessException("Falta configurar el correo en el servidor "
					+ "(variables MAIL_HOST, MAIL_USER, MAIL_PASSWORD)");

		Negocio negocio = negocioRepositorio.obtener();
		try {
			byte[] pdf = ride.generarPdf(f);
			String base = "factura-" + f.numero();
			correo.enviar(negocio.getNombre(), destino,
					"Factura electrónica " + f.numero() + " - " + negocio.getNombre(),
					"Estimado/a " + f.razonSocial() + ",\n\n"
							+ "Adjuntamos su factura electrónica No. " + f.numero() + " emitida por " + negocio.getNombre()
							+ " por un total de $" + String.format(java.util.Locale.ROOT, "%.2f", f.total()) + ".\n"
							+ "Encontrará el PDF (representación impresa) y el archivo XML autorizado por el SRI.\n\n"
							+ "Gracias por su preferencia.\n" + negocio.getNombre() + "\n",
					List.of(new IEnviadorCorreo.Adjunto(base + ".pdf", "application/pdf", pdf),
							new IEnviadorCorreo.Adjunto(base + ".xml", "application/xml",
									XmlAutorizado.armar(f).getBytes(java.nio.charset.StandardCharsets.UTF_8))));
		} catch (CorreoException | IllegalStateException e) {
			facturaRepositorio.guardar(f.conEmail(destino).conCorreo(null, e.getMessage()));
			throw new BusinessException(e.getMessage());
		}
		return facturaRepositorio.guardar(f.conEmail(destino).conCorreo(LocalDateTime.now(), null));
	}

	/** Al autorizarse, si hay correo del cliente y el servidor lo permite, se envia solo; un fallo no afecta la factura. */
	private Factura enviarAutomatico(Factura f) {
		if (f.email() == null || f.email().isBlank() || !correo.configurado()) return f;
		try {
			return enviarPorCorreo(f.idfactura(), null);
		} catch (RuntimeException e) {
			return facturaRepositorio.buscarPorId(f.idfactura()).orElse(f);
		}
	}

	@Override
	public Factura obtenerDeCuenta(int idcuenta) {
		List<Factura> lista = facturaRepositorio.listarPorCuenta(idcuenta);
		return lista.isEmpty() ? null : lista.get(0);
	}

	@Override
	public List<Factura> listarPorFecha(LocalDate fecha) {
		return facturaRepositorio.listarPorFecha(fecha);
	}

	// ───────────── Envio y autorizacion ─────────────

	/** Envia al SRI y consulta la autorizacion. Un fallo de comunicacion deja la factura en ERROR para reintentar. */
	private Factura procesar(Factura f) {
		try {
			var recepcion = sri.enviar(f.xml(), f.ambiente());
			boolean yaRegistrada = recepcion.mensajes().stream().anyMatch(m -> "43".equals(m.identificador()));
			if (!recepcion.recibida() && !yaRegistrada)
				return facturaRepositorio.guardar(f.conResultado(Factura.RECHAZADA, null, null,
						textoMensajes(recepcion.mensajes(), "El SRI devolvió el comprobante")));
			f = facturaRepositorio.guardar(f.conResultado(Factura.ENVIADA, null, null, null));
			return consultar(f);
		} catch (SriNoDisponibleException e) {
			return facturaRepositorio.guardar(f.conResultado(Factura.ERROR, null, null, e.getMessage()));
		}
	}

	private Factura consultar(Factura f) {
		try {
			for (int intento = 1; intento <= INTENTOS_AUTORIZACION; intento++) {
				var aut = sri.consultarAutorizacion(f.claveAcceso(), f.ambiente());
				if (aut.autorizado())
					return enviarAutomatico(facturaRepositorio.guardar(f.conResultado(Factura.AUTORIZADA,
							aut.numeroAutorizacion(), aut.fechaAutorizacion(), null)));
				if (aut.estado() != null && aut.estado().toUpperCase().contains("NO AUTORIZADO"))
					return facturaRepositorio.guardar(f.conResultado(Factura.RECHAZADA, null, null,
							textoMensajes(aut.mensajes(), "El SRI no autorizó la factura")));
				if (intento < INTENTOS_AUTORIZACION) pausar();
			}
			// el SRI aun la esta procesando: queda ENVIADA y se consulta luego
			return facturaRepositorio.guardar(f.conResultado(Factura.ENVIADA, null, null,
					"El SRI aún está procesando la factura. Consulta de nuevo en unos minutos."));
		} catch (SriNoDisponibleException e) {
			return facturaRepositorio.guardar(f.conResultado(Factura.ENVIADA, null, null,
					"No se pudo consultar la autorización: " + e.getMessage()));
		}
	}

	private void pausar() {
		try {
			Thread.sleep(pausaEntreConsultas.toMillis());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static String textoMensajes(List<MensajeSri> mensajes, String porDefecto) {
		if (mensajes == null || mensajes.isEmpty()) return porDefecto;
		return mensajes.stream().map(MensajeSri::comoTexto).collect(Collectors.joining(" | "));
	}

	// ───────────── Armado de la factura ─────────────

	private static void validarEmisor(Negocio n) {
		if (n.getRuc() == null || !com.lachozag4.pisip.dominio.servicios.IdentificacionEcuador.rucValido(n.getRuc())
				|| n.getRazonSocial() == null || n.getRazonSocial().isBlank() || n.getDireccionMatriz() == null
				|| n.getDireccionMatriz().isBlank())
			throw new BusinessException("Completa los datos para facturar en Mi negocio: RUC, razón social y dirección");
	}

	private static Comprador comprador(DatosComprador d) {
		String id = d == null || d.identificacion() == null ? "" : d.identificacion().trim();
		String email = d == null || d.email() == null ? null : d.email().trim();
		if (email != null && !email.isEmpty() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
			throw new BusinessException("El correo del cliente no es válido");
		String direccion = d == null ? null : d.direccion();
		String telefono = d == null ? null : d.telefono();

		if (id.isEmpty() || id.equals(IdentificacionEcuador.CONSUMIDOR_FINAL))
			return new Comprador("07", IdentificacionEcuador.CONSUMIDOR_FINAL, "CONSUMIDOR FINAL", direccion, email,
					telefono);

		var tipo = IdentificacionEcuador.clasificar(id);
		if (tipo == null)
			throw new BusinessException("La identificación del cliente no es válida: usa una cédula, RUC o pasaporte correctos");
		String razon = d.razonSocial() == null ? "" : d.razonSocial().trim();
		if (razon.isEmpty())
			throw new BusinessException("Escribe el nombre o razón social del cliente");
		String codigo = switch (tipo) {
			case CEDULA -> "05";
			case RUC -> "04";
			case PASAPORTE -> "06";
			case CONSUMIDOR_FINAL -> "07";
		};
		return new Comprador(codigo, id, razon, direccion, email, telefono);
	}

	private FacturaCalculo.Resultado calcular(int idcuenta) {
		List<LineaVenta> lineas = new ArrayList<>();
		for (Pedido pedido : pedidoRepositorio.listarPorCuenta(idcuenta)) {
			if (Pedido.ESTADO_CANCELADO.equals(pedido.getEstado()) || pedido.getDetalles() == null) continue;
			for (PedidoDetalle d : pedido.getDetalles()) {
				var p = d.getProducto();
				lineas.add(new LineaVenta(p != null ? "P" + p.getIdproducto() : "P0", p != null ? p.getNombre() : "Producto",
						d.getCantidad(), d.getPrecioUnitario(),
						p != null ? p.getTarifaIva() : com.lachozag4.pisip.dominio.servicios.CalculoIva.TARIFA_GENERAL));
			}
		}
		try {
			return FacturaCalculo.calcular(lineas);
		} catch (IllegalArgumentException e) {
			throw new BusinessException(e.getMessage());
		}
	}

	/** Formas de pago del SRI a partir de los pagos reales, ajustadas para sumar exactamente el total facturado. */
	private List<PagoFactura> pagos(int idcuenta, double importeTotal) {
		Map<String, Double> porForma = new LinkedHashMap<>();
		for (Pago p : pagoRepositorio.listarPorCuenta(idcuenta)) {
			if (p.isAnulado()) continue;
			String forma = switch (p.getMetodo() == null ? "" : p.getMetodo().toUpperCase()) {
				case Pago.METODO_EFECTIVO -> "01";
				case Pago.METODO_TARJETA -> "19";
				case Pago.METODO_TRANSFERENCIA -> "20";
				default -> "20";
			};
			porForma.merge(forma, p.getMonto(), Double::sum);
		}
		if (porForma.isEmpty()) return List.of(new PagoFactura("01", importeTotal));

		double suma = porForma.values().stream().mapToDouble(Double::doubleValue).sum();
		List<PagoFactura> lista = new ArrayList<>();
		double asignado = 0;
		int i = 0;
		for (var e : porForma.entrySet()) {
			i++;
			double monto = i == porForma.size() ? FacturaCalculo.redondear(importeTotal - asignado)
					: FacturaCalculo.redondear(importeTotal * e.getValue() / suma);
			asignado += monto;
			if (monto > 0) lista.add(new PagoFactura(e.getKey(), monto));
		}
		return lista.isEmpty() ? List.of(new PagoFactura("01", importeTotal)) : lista;
	}
}
