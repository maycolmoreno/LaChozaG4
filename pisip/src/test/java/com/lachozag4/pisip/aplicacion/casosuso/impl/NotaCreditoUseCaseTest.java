package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.INotaCreditoUseCase.ItemAcreditar;
import com.lachozag4.pisip.aplicacion.casosuso.impl.FacturaUseCaseTest.CorreoSimulado;
import com.lachozag4.pisip.aplicacion.casosuso.impl.FacturaUseCaseTest.FacturasEnMemoria;
import com.lachozag4.pisip.aplicacion.casosuso.impl.FacturaUseCaseTest.SriSimulado;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.dominio.entidades.NotaCredito;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.dominio.repositorios.INotaCreditoRepositorio;
import com.lachozag4.pisip.dominio.servicios.ClaveAcceso;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.MensajeSri;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.RespuestaAutorizacion;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.RespuestaRecepcion;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder;

class NotaCreditoUseCaseTest {

	static class NotasEnMemoria implements INotaCreditoRepositorio {
		final List<NotaCredito> datos = new ArrayList<>();

		@Override
		public NotaCredito guardar(NotaCredito n) {
			if (n.idnota() == 0) {
				NotaCredito nueva = n.conId(datos.size() + 1);
				datos.add(nueva);
				return nueva;
			}
			datos.set(n.idnota() - 1, n);
			return n;
		}

		@Override
		public Optional<NotaCredito> buscarPorId(int id) {
			return datos.stream().filter(x -> x.idnota() == id).findFirst();
		}

		@Override
		public List<NotaCredito> listarPorFactura(int idfactura) {
			List<NotaCredito> r = new ArrayList<>(datos.stream().filter(x -> x.idfactura() == idfactura).toList());
			java.util.Collections.reverse(r);
			return r;
		}

		@Override
		public List<NotaCredito> listarPorFecha(LocalDate fecha) {
			return datos;
		}
	}

	private final INegocioRepositorio negocios = mock(INegocioRepositorio.class);
	private FacturasEnMemoria facturas;
	private NotasEnMemoria notas;
	private SriSimulado sri;
	private CorreoSimulado correo;
	private NotaCreditoUseCaseImpl useCase;
	private Factura factura;

	private static Negocio negocio(int ambiente) {
		return new Negocio("La Choza", "Restaurante", null, "$", null, "1105750077001", "La Choza SA", "Calle 1 y Av. 2",
				"001", "001", "Contribuyente Régimen RIMPE", ambiente);
	}

	/** Factura autorizada de verdad: 3 conos (1.50), 2 helados (2.35) y una entrada sin IVA (1.00) = 10.20. */
	private Factura facturaAutorizada(String email) {
		var calculo = FacturaCalculo.calcular(List.of(new LineaVenta("P1", "Cono", 3, 1.50, 15),
				new LineaVenta("P2", "Helado doble", 2, 2.35, 15), new LineaVenta("P3", "Entrada niño", 1, 1.00, 0)));
		String clave = ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", 1, "001", "001", 7, "12345678");
		String xml = FacturaXmlBuilder.construir(
				new FacturaXmlBuilder.Emisor("1105750077001", "La Choza SA", "La Choza", "Calle 1 y Av. 2", "001", "001", true),
				new FacturaXmlBuilder.Comprador("05", "1710034065", "Juan Pérez", null, email, null), clave, 1, 7,
				LocalDate.of(2026, 11, 29), calculo, List.of(new FacturaXmlBuilder.PagoFactura("01", calculo.importeTotal())));
		return facturas.guardar(new Factura(0, 10, "001", "001", 7, clave, 1, Factura.AUTORIZADA,
				LocalDateTime.of(2026, 11, 29, 15, 30), "05", "1710034065", "Juan Pérez", email, null,
				calculo.totalSinImpuestos(), calculo.totalIva(), calculo.importeTotal(), xml, clave,
				LocalDateTime.of(2026, 11, 29, 15, 31), null, "cajero", null, null));
	}

	private static RespuestaAutorizacion autorizada() {
		return new RespuestaAutorizacion("AUTORIZADO", "2911202604110575007700110010000000011234567816",
				LocalDateTime.of(2026, 11, 30, 10, 0), List.of());
	}

	@BeforeEach
	void preparar() {
		facturas = new FacturasEnMemoria();
		notas = new NotasEnMemoria();
		sri = new SriSimulado();
		correo = new CorreoSimulado();
		when(negocios.obtener()).thenReturn(negocio(1));
		useCase = new NotaCreditoUseCaseImpl(facturas, notas, negocios, sri, correo, n -> "%PDF-nc".getBytes(),
				Duration.ZERO);
		factura = facturaAutorizada(null);
	}

	@Test
	void unaFacturaAConsumidorFinalNoSePuedeAcreditarYNoSeEnviaNadaAlSri() {
		var f = factura;
		var aConsumidorFinal = facturas.guardar(new Factura(0, f.idcuenta(), f.establecimiento(), f.puntoEmision(), 8,
				f.claveAcceso().substring(0, 40) + "00000008", f.ambiente(), Factura.AUTORIZADA, f.fechaEmision(), "07",
				"9999999999999", "CONSUMIDOR FINAL", null, null, f.subtotal(), f.iva(), f.total(), f.xml(),
				f.numeroAutorizacion(), f.fechaAutorizacion(), null, "cajero", null, null));

		assertThatThrownBy(() -> useCase.emitir(aConsumidorFinal.idfactura(), List.of(), "Anulación", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("consumidor final");
		assertThatThrownBy(() -> useCase.lineasDisponibles(aConsumidorFinal.idfactura()))
				.isInstanceOf(BusinessException.class).hasMessageContaining("consumidor final");
		assertThat(sri.enviados).isZero();
		assertThat(notas.datos).isEmpty();
	}

	@Test
	void sinItemsAcreditaTodaLaFacturaYQuedaAutorizada() {
		sri.autorizaciones.add(autorizada());

		NotaCredito n = useCase.emitir(factura.idfactura(), List.of(), "Anulación de la venta", "cajero");

		assertThat(n.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(n.total()).isEqualTo(factura.total());
		assertThat(n.subtotal()).isEqualTo(factura.subtotal());
		assertThat(n.iva()).isEqualTo(factura.iva());
		assertThat(n.numeroFactura()).isEqualTo("001-001-000000007");
		assertThat(n.claveAcceso().substring(8, 10)).isEqualTo("04");
		assertThat(n.motivo()).isEqualTo("Anulación de la venta");
		assertThat(n.xml()).contains("<notaCredito").contains("<numDocModificado>001-001-000000007</numDocModificado>")
				.contains("<valorModificacion>10.20</valorModificacion>");
		assertThat(sri.enviados).isEqualTo(1);
	}

	@Test
	void sePuedeAcreditarPorPartesHastaCompletarLaFactura() {
		sri.autorizaciones.add(autorizada());
		NotaCredito n1 = useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 2)), "Devolución de 2 conos", "c");
		assertThat(n1.total()).isEqualTo(3.00);

		sri.autorizaciones.add(autorizada());
		NotaCredito n2 = useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 1), new ItemAcreditar(3, 1)),
				"Devolución de un cono y la entrada", "c");
		assertThat(n2.total()).isEqualTo(2.50);

		// lo que falta: los 2 helados (4.70)
		sri.autorizaciones.add(autorizada());
		NotaCredito n3 = useCase.emitir(factura.idfactura(), List.of(), "Devolución del resto", "c");
		assertThat(n3.total()).isEqualTo(4.70);

		assertThat(n1.total() + n2.total() + n3.total()).isEqualTo(10.20);
		assertThat(n3.numero()).isEqualTo("001-001-000000003");

		// ya no queda nada por acreditar
		assertThatThrownBy(() -> useCase.emitir(factura.idfactura(), List.of(), "otra", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("ya fue acreditada por completo");
	}

	@Test
	void noSePuedeAcreditarMasDeLoFacturadoNiDeLoYaAcreditado() {
		sri.autorizaciones.add(autorizada());
		useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 2)), "Dos conos", "c");

		assertThatThrownBy(() -> useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 2)), "Otros dos", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("solo se puede acreditar 1 unidad");
		assertThatThrownBy(() -> useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(9, 1)), "x", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("no pertenece");
	}

	@Test
	void lineasDisponiblesRestaLoYaAcreditado() {
		sri.autorizaciones.add(autorizada());
		useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 2)), "Dos conos", "c");

		var d = useCase.lineasDisponibles(factura.idfactura());
		assertThat(d).hasSize(3);
		assertThat(d.get(0).descripcion()).isEqualTo("Cono");
		assertThat(d.get(0).disponible()).isEqualTo(1);
		assertThat(d.get(1).disponible()).isEqualTo(2);
	}

	@Test
	void unaNotaRechazadaNoDescuentaNada() {
		sri.recepcion = new RespuestaRecepcion("DEVUELTA", List.of(new MensajeSri("35", "ARCHIVO NO CUMPLE", null, "ERROR")));
		NotaCredito mala = useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 3)), "Tres conos", "c");
		assertThat(mala.estado()).isEqualTo(Factura.RECHAZADA);
		assertThat(mala.mensajes()).contains("35");

		sri.recepcion = new RespuestaRecepcion("RECIBIDA", List.of());
		sri.autorizaciones.add(autorizada());
		NotaCredito buena = useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 3)), "Tres conos", "c");
		assertThat(buena.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(buena.total()).isEqualTo(4.50);
	}

	@Test
	void validaElMotivoLaFacturaLaFirmaYElAmbiente() {
		assertThatThrownBy(() -> useCase.emitir(factura.idfactura(), List.of(), "  ", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("motivo");

		sri.firma = false;
		assertThatThrownBy(() -> useCase.emitir(factura.idfactura(), List.of(), "x", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("firma electrónica");
		sri.firma = true;

		when(negocios.obtener()).thenReturn(negocio(2));
		assertThatThrownBy(() -> useCase.emitir(factura.idfactura(), List.of(), "x", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("mismo ambiente");

		var pendiente = facturas.guardar(factura.conId(0).conResultado(Factura.ERROR, null, null, "x"));
		when(negocios.obtener()).thenReturn(negocio(1));
		assertThatThrownBy(() -> useCase.emitir(pendiente.idfactura(), List.of(), "x", "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("autorizada");
		assertThat(notas.datos).isEmpty();
	}

	@Test
	void conElSriCaidoQuedaEnErrorYSePuedeReintentarConElMismoNumero() {
		sri.sriCaido = true;
		NotaCredito n = useCase.emitir(factura.idfactura(), List.of(), "Anulación", "c");
		assertThat(n.estado()).isEqualTo(Factura.ERROR);

		sri.sriCaido = false;
		sri.autorizaciones.add(autorizada());
		NotaCredito ok = useCase.reintentar(n.idnota());
		assertThat(ok.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(ok.numero()).isEqualTo(n.numero());
		assertThat(notas.datos).hasSize(1);

		assertThatThrownBy(() -> useCase.reintentar(ok.idnota())).isInstanceOf(BusinessException.class);
	}

	@Test
	void alAutorizarseSeEnviaPorCorreoSiLaFacturaTieneCorreoDelCliente() {
		factura = facturaAutorizada("juan@correo.com");
		sri.autorizaciones.add(autorizada());

		NotaCredito n = useCase.emitir(factura.idfactura(), List.of(new ItemAcreditar(1, 1)), "Un cono devuelto", "c");

		assertThat(n.correoEnviado()).isNotNull();
		assertThat(correo.enviados).hasSize(1);
		assertThat(correo.enviados.get(0)[1]).isEqualTo("juan@correo.com");
		assertThat(correo.enviados.get(0)[2]).contains("Nota de crédito").contains(n.numero());
		assertThat(correo.enviados.get(0)[3]).contains("001-001-000000007").contains("Un cono devuelto");
		assertThat(correo.adjuntos.get(0)).extracting(IEnviadorCorreo.Adjunto::nombre)
				.containsExactly("nota-credito-" + n.numero() + ".pdf", "nota-credito-" + n.numero() + ".xml");
	}

	@Test
	void siElCorreoFallaLaNotaSigueAutorizada() {
		facturas.datos.clear();
		factura = facturaAutorizada("juan@correo.com");
		correo.falla = true;
		sri.autorizaciones.add(autorizada());

		NotaCredito n = useCase.emitir(factura.idfactura(), List.of(), "Anulación", "c");

		assertThat(n.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(n.correoEnviado()).isNull();
		assertThat(n.correoError()).contains("buzón no existe");
	}

	@Test
	void elEnvioManualValidaElEstadoYElCorreo() {
		sri.sriCaido = true;
		NotaCredito pendiente = useCase.emitir(factura.idfactura(), List.of(), "Anulación", "c");
		assertThatThrownBy(() -> useCase.enviarPorCorreo(pendiente.idnota(), "a@b.com"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("autorizada");

		sri.sriCaido = false;
		sri.autorizaciones.add(autorizada());
		NotaCredito ok = useCase.reintentar(pendiente.idnota());

		assertThatThrownBy(() -> useCase.enviarPorCorreo(ok.idnota(), null))
				.isInstanceOf(BusinessException.class).hasMessageContaining("correo del cliente");
		assertThatThrownBy(() -> useCase.enviarPorCorreo(ok.idnota(), "no-es-correo"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("no es válido");

		NotaCredito enviada = useCase.enviarPorCorreo(ok.idnota(), "otro@correo.com");
		assertThat(enviada.correoEnviado()).isNotNull();
		assertThat(correo.enviados.get(0)[1]).isEqualTo("otro@correo.com");
	}
}
