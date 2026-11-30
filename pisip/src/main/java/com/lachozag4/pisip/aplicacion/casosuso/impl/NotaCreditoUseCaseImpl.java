package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.INotaCreditoUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.dominio.entidades.NotaCredito;
import com.lachozag4.pisip.dominio.repositorios.IFacturaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.dominio.repositorios.INotaCreditoRepositorio;
import com.lachozag4.pisip.dominio.servicios.ClaveAcceso;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;
import com.lachozag4.pisip.dominio.servicios.IGeneradorRideNotaCredito;
import com.lachozag4.pisip.dominio.servicios.IServicioSri;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.LineaDisponible;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.LineaFactura;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.Seleccion;
import com.lachozag4.pisip.dominio.servicios.XmlAutorizado;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Comprador;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Emisor;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlLector;
import com.lachozag4.pisip.infraestructura.sri.NotaCreditoXmlBuilder;

public class NotaCreditoUseCaseImpl implements INotaCreditoUseCase {

	private final IFacturaRepositorio facturaRepositorio;
	private final INotaCreditoRepositorio notaRepositorio;
	private final INegocioRepositorio negocioRepositorio;
	private final IServicioSri sri;
	private final IEnviadorCorreo correo;
	private final IGeneradorRideNotaCredito ride;
	private final EnvioSri envio;

	public NotaCreditoUseCaseImpl(IFacturaRepositorio facturaRepositorio, INotaCreditoRepositorio notaRepositorio,
			INegocioRepositorio negocioRepositorio, IServicioSri sri, IEnviadorCorreo correo,
			IGeneradorRideNotaCredito ride, Duration pausaEntreConsultas) {
		this.facturaRepositorio = facturaRepositorio;
		this.notaRepositorio = notaRepositorio;
		this.negocioRepositorio = negocioRepositorio;
		this.sri = sri;
		this.correo = correo;
		this.ride = ride;
		this.envio = new EnvioSri(sri, pausaEntreConsultas);
	}

	@Override
	public List<LineaDisponible> lineasDisponibles(int idfactura) {
		Factura f = facturaAutorizada(idfactura);
		return NotaCreditoCalculo.disponibles(lineasDe(f), acreditadoDe(idfactura));
	}

	@Override
	public NotaCredito emitir(int idfactura, List<ItemAcreditar> items, String motivo, String usuario) {
		Factura f = facturaAutorizada(idfactura);

		String razon = motivo == null ? "" : motivo.trim();
		if (razon.isEmpty())
			throw new BusinessException("Escribe el motivo de la nota de crédito");
		if (razon.length() > 300)
			throw new BusinessException("El motivo no puede pasar de 300 caracteres");

		Negocio negocio = negocioRepositorio.obtener();
		FacturaUseCaseImpl.validarEmisor(negocio);
		if (!sri.firmaConfigurada())
			throw new BusinessException("Falta configurar la firma electrónica en el servidor "
					+ "(variables SRI_FIRMA_RUTA y SRI_FIRMA_CLAVE)");
		if (negocio.getAmbiente() != f.ambiente())
			throw new BusinessException("La factura se emitió en el ambiente de "
					+ (f.ambiente() == 2 ? "producción" : "pruebas") + " y Mi negocio está en "
					+ (negocio.getAmbiente() == 2 ? "producción" : "pruebas") + ". Una nota de crédito debe emitirse en el mismo ambiente");

		List<Seleccion> selecciones = items == null ? List.of()
				: items.stream().map(i -> new Seleccion(i.linea(), i.cantidad())).toList();
		NotaCreditoCalculo.Resultado calculo;
		try {
			calculo = NotaCreditoCalculo.calcular(lineasDe(f), acreditadoDe(idfactura), selecciones);
		} catch (IllegalArgumentException e) {
			throw new BusinessException(e.getMessage());
		}

		int ambiente = negocio.getAmbiente();
		int secuencial = facturaRepositorio.siguienteSecuencial(ClaveAcceso.COD_NOTA_CREDITO, ambiente,
				negocio.getEstablecimiento(), negocio.getPuntoEmision());
		LocalDate hoy = LocalDate.now();
		String clave = ClaveAcceso.generar(ClaveAcceso.COD_NOTA_CREDITO, hoy, negocio.getRuc(), ambiente,
				negocio.getEstablecimiento(), negocio.getPuntoEmision(), secuencial, ClaveAcceso.codigoNumericoAleatorio());

		Emisor emisor = new Emisor(negocio.getRuc(), negocio.getRazonSocial(), negocio.getNombre(),
				negocio.getDireccionMatriz(), negocio.getEstablecimiento(), negocio.getPuntoEmision(),
				negocio.getLeyendaRegimen() != null && negocio.getLeyendaRegimen().toUpperCase().contains("RIMPE"));
		Comprador comprador = new Comprador(f.tipoIdentificacion(), f.identificacion(), f.razonSocial(), f.direccion(),
				f.email(), null);
		String xml = NotaCreditoXmlBuilder.construir(emisor, comprador, clave, ambiente, secuencial, hoy, f.numero(),
				f.fechaEmision().toLocalDate(), razon, calculo);

		String firmado;
		try {
			firmado = sri.firmar(xml);
		} catch (IllegalStateException e) {
			throw new BusinessException(e.getMessage());
		}

		NotaCredito nota = notaRepositorio.guardar(new NotaCredito(0, idfactura, f.numero(), negocio.getEstablecimiento(),
				negocio.getPuntoEmision(), secuencial, clave, ambiente, Factura.PENDIENTE, LocalDateTime.now(), razon,
				calculo.totalSinImpuestos(), calculo.totalIva(), calculo.valorModificacion(), firmado, null, null, null,
				usuario, null, null));
		return procesar(nota);
	}

	@Override
	public NotaCredito reintentar(int idnota) {
		NotaCredito n = obtener(idnota);
		switch (n.estado()) {
			case Factura.AUTORIZADA -> throw new BusinessException("La nota de crédito ya está autorizada");
			case Factura.RECHAZADA -> throw new BusinessException(
					"El SRI rechazó esta nota de crédito. Corrige el motivo y emite una nueva desde la factura");
			case Factura.ENVIADA -> {
				return consultar(n);
			}
			default -> {
				return procesar(n);
			}
		}
	}

	@Override
	public NotaCredito obtener(int idnota) {
		return notaRepositorio.buscarPorId(idnota)
				.orElseThrow(() -> new NotFoundException("Nota de crédito no encontrada con ID: " + idnota));
	}

	@Override
	public List<NotaCredito> listarPorFactura(int idfactura) {
		return notaRepositorio.listarPorFactura(idfactura);
	}

	@Override
	public List<NotaCredito> listarPorFecha(LocalDate fecha) {
		return notaRepositorio.listarPorFecha(fecha);
	}

	@Override
	public byte[] generarRide(int idnota) {
		return ride.generarPdf(obtener(idnota));
	}

	@Override
	public NotaCredito enviarPorCorreo(int idnota, String correoDestino) {
		NotaCredito n = obtener(idnota);
		if (!Factura.AUTORIZADA.equals(n.estado()))
			throw new BusinessException("Solo se envía por correo una nota de crédito autorizada por el SRI");
		Factura f = facturaRepositorio.buscarPorId(n.idfactura())
				.orElseThrow(() -> new NotFoundException("Factura no encontrada con ID: " + n.idfactura()));

		String destino = correoDestino != null && !correoDestino.isBlank() ? correoDestino.trim()
				: (f.email() == null ? "" : f.email().trim());
		if (destino.isEmpty())
			throw new BusinessException("Escribe el correo del cliente para enviarle la nota de crédito");
		if (!destino.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
			throw new BusinessException("El correo del cliente no es válido");
		if (!correo.configurado())
			throw new BusinessException("Falta configurar el correo en el servidor "
					+ "(variables MAIL_HOST, MAIL_USER, MAIL_PASSWORD)");

		Negocio negocio = negocioRepositorio.obtener();
		try {
			byte[] pdf = ride.generarPdf(n);
			String base = "nota-credito-" + n.numero();
			correo.enviar(negocio.getNombre(), destino, "Nota de crédito electrónica " + n.numero() + " - " + negocio.getNombre(),
					"Estimado/a " + f.razonSocial() + ",\n\n"
							+ "Adjuntamos la nota de crédito electrónica No. " + n.numero() + " emitida por " + negocio.getNombre()
							+ " que modifica la factura " + n.numeroFactura() + " por un valor de $"
							+ String.format(java.util.Locale.ROOT, "%.2f", n.total()) + ".\n"
							+ "Motivo: " + n.motivo() + "\n"
							+ "Encontrará el PDF (representación impresa) y el archivo XML autorizado por el SRI.\n\n"
							+ negocio.getNombre() + "\n",
					List.of(new IEnviadorCorreo.Adjunto(base + ".pdf", "application/pdf", pdf),
							new IEnviadorCorreo.Adjunto(base + ".xml", "application/xml",
									XmlAutorizado.armar(n.numeroAutorizacion(), n.fechaAutorizacion(), n.ambiente(), n.xml())
											.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
		} catch (CorreoException | IllegalStateException e) {
			notaRepositorio.guardar(n.conCorreo(null, e.getMessage()));
			throw new BusinessException(e.getMessage());
		}
		return notaRepositorio.guardar(n.conCorreo(LocalDateTime.now(), null));
	}

	// ───────────── Envio y autorizacion ─────────────

	private NotaCredito procesar(NotaCredito n) {
		NotaCredito[] actual = { n };
		var r = envio.enviar(n.xml(), n.claveAcceso(), n.ambiente(), "la nota de crédito",
				() -> actual[0] = notaRepositorio.guardar(actual[0].conResultado(Factura.ENVIADA, null, null, null)));
		return aplicar(actual[0], r);
	}

	private NotaCredito consultar(NotaCredito n) {
		return aplicar(n, envio.consultar(n.claveAcceso(), n.ambiente(), "la nota de crédito"));
	}

	private NotaCredito aplicar(NotaCredito n, EnvioSri.Resultado r) {
		NotaCredito guardada = notaRepositorio
				.guardar(n.conResultado(r.estado(), r.numeroAutorizacion(), r.fecha(), r.mensajes()));
		return r.autorizada() ? enviarAutomatico(guardada) : guardada;
	}

	/** Al autorizarse, si la factura tiene correo del cliente y el servidor lo permite, se envia sola. */
	private NotaCredito enviarAutomatico(NotaCredito n) {
		if (!correo.configurado()) return n;
		var f = facturaRepositorio.buscarPorId(n.idfactura());
		if (f.isEmpty() || f.get().email() == null || f.get().email().isBlank()) return n;
		try {
			return enviarPorCorreo(n.idnota(), null);
		} catch (RuntimeException e) {
			return notaRepositorio.buscarPorId(n.idnota()).orElse(n);
		}
	}

	// ───────────── Datos de la factura ─────────────

	private Factura facturaAutorizada(int idfactura) {
		Factura f = facturaRepositorio.buscarPorId(idfactura)
				.orElseThrow(() -> new NotFoundException("Factura no encontrada con ID: " + idfactura));
		if (!Factura.AUTORIZADA.equals(f.estado()))
			throw new BusinessException("Solo se puede acreditar una factura autorizada por el SRI");
		if ("07".equals(f.tipoIdentificacion()))
			throw new BusinessException("El SRI no permite notas de crédito a consumidor final (error 69). "
					+ "Para anular esta venta usa la anulación de comprobantes en el SRI en línea; "
					+ "para futuras ventas con devolución, emite la factura con la identificación del cliente");
		return f;
	}

	private static List<LineaFactura> lineasDe(Factura f) {
		try {
			return FacturaXmlLector.lineas(f.xml());
		} catch (IllegalStateException e) {
			throw new BusinessException(e.getMessage());
		}
	}

	/** Cantidad ya acreditada por linea: suma lo de las notas vigentes (las rechazadas no acreditan). */
	private Map<Integer, Integer> acreditadoDe(int idfactura) {
		Map<Integer, Integer> total = new LinkedHashMap<>();
		for (NotaCredito n : notaRepositorio.listarPorFactura(idfactura)) {
			if (!n.vigente() || n.xml() == null) continue;
			FacturaXmlLector.acreditado(n.xml()).forEach((linea, cantidad) -> total.merge(linea, cantidad, Integer::sum));
		}
		return total;
	}
}
