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

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IFacturaUseCase.DatosComprador;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.SriNoDisponibleException;
import com.lachozag4.pisip.dominio.entidades.Categoria;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.dominio.entidades.Pago;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IFacturaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;
import com.lachozag4.pisip.dominio.servicios.IGeneradorRide;
import com.lachozag4.pisip.dominio.servicios.IServicioSri;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.MensajeSri;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.RespuestaAutorizacion;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.RespuestaRecepcion;

class FacturaUseCaseTest {

	/** Repositorio en memoria. */
	static class FacturasEnMemoria implements IFacturaRepositorio {
		final List<Factura> datos = new ArrayList<>();
		int ultimo = 0;

		@Override
		public Factura guardar(Factura f) {
			if (f.idfactura() == 0) {
				Factura nueva = f.conId(datos.size() + 1);
				datos.add(nueva);
				return nueva;
			}
			datos.set(f.idfactura() - 1, f);
			return f;
		}

		@Override
		public Optional<Factura> buscarPorId(int id) {
			return datos.stream().filter(x -> x.idfactura() == id).findFirst();
		}

		@Override
		public List<Factura> listarPorCuenta(int idcuenta) {
			List<Factura> r = new ArrayList<>(datos.stream().filter(x -> x.idcuenta() == idcuenta).toList());
			java.util.Collections.reverse(r);
			return r;
		}

		@Override
		public List<Factura> listarPorFecha(LocalDate fecha) {
			return datos;
		}

		@Override
		public int siguienteSecuencial(String tipo, int ambiente, String estab, String pto) {
			return ++ultimo;
		}
	}

	/** SRI simulado con respuestas programables. */
	static class SriSimulado implements IServicioSri {
		boolean firma = true;
		RespuestaRecepcion recepcion = new RespuestaRecepcion("RECIBIDA", List.of());
		List<Object> autorizaciones = new ArrayList<>(); // RespuestaAutorizacion o SriNoDisponibleException
		boolean sriCaido = false;
		int enviados = 0;
		int consultas = 0;

		@Override public boolean firmaConfigurada() { return firma; }
		@Override public String firmar(String xml) { return xml; }

		@Override
		public RespuestaRecepcion enviar(String xml, int ambiente) {
			enviados++;
			if (sriCaido) throw new SriNoDisponibleException("sin conexión");
			return recepcion;
		}

		@Override
		public RespuestaAutorizacion consultarAutorizacion(String clave, int ambiente) {
			consultas++;
			Object o = autorizaciones.isEmpty() ? new RespuestaAutorizacion(null, null, null, List.of())
					: autorizaciones.remove(0);
			if (o instanceof SriNoDisponibleException e) throw e;
			return (RespuestaAutorizacion) o;
		}
	}

	/** Correo simulado: guarda lo enviado. */
	static class CorreoSimulado implements IEnviadorCorreo {
		boolean configurado = true;
		boolean falla = false;
		final List<String[]> enviados = new ArrayList<>();
		final List<List<Adjunto>> adjuntos = new ArrayList<>();

		@Override public boolean configurado() { return configurado; }

		@Override
		public void enviar(String nombre, String para, String asunto, String cuerpo, List<Adjunto> adj) {
			if (falla) throw new CorreoException("No se pudo enviar el correo: 550 buzón no existe");
			enviados.add(new String[] { nombre, para, asunto, cuerpo });
			adjuntos.add(adj);
		}
	}

	private final CorreoSimulado correo = new CorreoSimulado();
	private final IGeneradorRide ridePdf = f -> "%PDF-simulado".getBytes();

	private final ICuentaRepositorio cuentas = mock(ICuentaRepositorio.class);
	private final IPedidoRepositorio pedidos = mock(IPedidoRepositorio.class);
	private final IPagoRepositorio pagos = mock(IPagoRepositorio.class);
	private final INegocioRepositorio negocios = mock(INegocioRepositorio.class);
	private FacturasEnMemoria facturas;
	private SriSimulado sri;
	private FacturaUseCaseImpl useCase;

	private static Negocio negocio(String ruc) {
		return new Negocio("La Choza", "Restaurante", null, "$", null, ruc, "La Choza SA", "Calle 1 y Av. 2", "001", "001",
				"Contribuyente Régimen RIMPE", 1);
	}

	private static PedidoDetalle linea(String nombre, double precio, int cantidad, double tarifa) {
		var p = new Producto(1, nombre, precio, 0, "", null, null, true, false, tarifa, new Categoria(1, "X", "", true));
		return new PedidoDetalle(1, p, null, cantidad, precio);
	}

	@BeforeEach
	void preparar() {
		facturas = new FacturasEnMemoria();
		sri = new SriSimulado();
		useCase = new FacturaUseCaseImpl(cuentas, pedidos, pagos, negocios, facturas, sri, correo, ridePdf, Duration.ZERO);

		var cuenta = mock(Cuenta.class);
		when(cuenta.getEstado()).thenReturn(Cuenta.ESTADO_PAGADA);
		when(cuentas.buscarPorId(10)).thenReturn(Optional.of(cuenta));
		when(negocios.obtener()).thenReturn(negocio("1105750077001"));

		var pedido = mock(Pedido.class);
		when(pedido.getEstado()).thenReturn("COMPLETADO");
		when(pedido.getDetalles()).thenReturn(List.of(linea("Cono", 1.50, 2, 15), linea("Entrada", 1.00, 1, 15)));
		when(pedidos.listarPorCuenta(10)).thenReturn(List.of(pedido));

		var pago = mock(Pago.class);
		when(pago.getMetodo()).thenReturn("EFECTIVO");
		when(pago.getMonto()).thenReturn(4.00);
		when(pago.isAnulado()).thenReturn(false);
		when(pagos.listarPorCuenta(10)).thenReturn(List.of(pago));
	}

	private static DatosComprador consumidorFinal() {
		return new DatosComprador(null, null, null, null, null);
	}

	private static RespuestaAutorizacion autorizada() {
		return new RespuestaAutorizacion("AUTORIZADO", "2911202601110575007700110010000000011234567811",
				LocalDateTime.of(2026, 11, 29, 15, 30), List.of());
	}

	@Test
	void facturaAConsumidorFinalYQuedaAutorizada() {
		sri.autorizaciones.add(autorizada());

		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "cajero");

		assertThat(f.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(f.numero()).isEqualTo("001-001-000000001");
		assertThat(f.total()).isEqualTo(4.00);
		assertThat(f.subtotal()).isEqualTo(3.48);
		assertThat(f.iva()).isEqualTo(0.52);
		assertThat(f.identificacion()).isEqualTo("9999999999999");
		assertThat(f.tipoIdentificacion()).isEqualTo("07");
		assertThat(f.claveAcceso()).hasSize(49);
		assertThat(f.numeroAutorizacion()).isNotBlank();
		assertThat(f.xml()).contains("<importeTotal>4.00</importeTotal>").contains("CONTRIBUYENTE RÉGIMEN RIMPE");
		assertThat(sri.enviados).isEqualTo(1);
	}

	@Test
	void usaLosDatosDelClienteConCedula() {
		sri.autorizaciones.add(autorizada());
		Factura f = useCase.facturarCuenta(10,
				new DatosComprador("1710034065", "Juan Pérez", "juan@correo.com", "Av. 10", null), "cajero");
		assertThat(f.tipoIdentificacion()).isEqualTo("05");
		assertThat(f.razonSocial()).isEqualTo("Juan Pérez");
		assertThat(f.xml()).contains("<identificacionComprador>1710034065</identificacionComprador>")
				.contains("juan@correo.com");
	}

	@Test
	void unaCuentaSinCobrarNoSeFactura() {
		var abierta = mock(Cuenta.class);
		when(abierta.getEstado()).thenReturn(Cuenta.ESTADO_ABIERTA);
		when(cuentas.buscarPorId(11)).thenReturn(Optional.of(abierta));
		assertThatThrownBy(() -> useCase.facturarCuenta(11, consumidorFinal(), "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("ya cobrada");
	}

	@Test
	void sinDatosDelEmisorPideCompletarlos() {
		when(negocios.obtener()).thenReturn(negocio(null));
		assertThatThrownBy(() -> useCase.facturarCuenta(10, consumidorFinal(), "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("Mi negocio");
	}

	@Test
	void sinFirmaElectronicaExplicaQueFalta() {
		sri.firma = false;
		assertThatThrownBy(() -> useCase.facturarCuenta(10, consumidorFinal(), "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("firma electrónica");
		assertThat(facturas.datos).isEmpty();
		assertThat(facturas.ultimo).as("no se gasta un secuencial").isZero();
	}

	@Test
	void consumidorFinalNoPuedePasarDe50Dolares() {
		var pedido = mock(Pedido.class);
		when(pedido.getEstado()).thenReturn("COMPLETADO");
		when(pedido.getDetalles()).thenReturn(List.of(linea("Parrillada", 55.00, 1, 15)));
		when(pedidos.listarPorCuenta(10)).thenReturn(List.of(pedido));
		assertThatThrownBy(() -> useCase.facturarCuenta(10, consumidorFinal(), "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("consumidor final");
		// con cedula si se puede
		sri.autorizaciones.add(autorizada());
		assertThat(useCase.facturarCuenta(10, new DatosComprador("1710034065", "Ana", null, null, null), "c").estado())
				.isEqualTo(Factura.AUTORIZADA);
	}

	@Test
	void unaIdentificacionInvalidaSeRechazaAntesDeGastarSecuencial() {
		assertThatThrownBy(() -> useCase.facturarCuenta(10, new DatosComprador("1710034066", "Ana", null, null, null), "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("identificación");
		assertThat(facturas.ultimo).isZero();
	}

	@Test
	void sinNombreDelClienteConIdentificacionPideElNombre() {
		assertThatThrownBy(() -> useCase.facturarCuenta(10, new DatosComprador("1710034065", " ", null, null, null), "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("razón social");
	}

	@Test
	void siElSriDevuelveElComprobanteQuedaRechazadaConElMotivo() {
		sri.recepcion = new RespuestaRecepcion("DEVUELTA",
				List.of(new MensajeSri("35", "ARCHIVO NO CUMPLE ESTRUCTURA XML", "campo x", "ERROR")));
		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThat(f.estado()).isEqualTo(Factura.RECHAZADA);
		assertThat(f.mensajes()).contains("35").contains("ARCHIVO NO CUMPLE ESTRUCTURA XML");
		assertThat(sri.consultas).isZero();
	}

	@Test
	void unaRechazadaPermiteEmitirOtraNueva() {
		sri.recepcion = new RespuestaRecepcion("DEVUELTA", List.of(new MensajeSri("35", "x", null, "ERROR")));
		useCase.facturarCuenta(10, consumidorFinal(), "c");
		sri.recepcion = new RespuestaRecepcion("RECIBIDA", List.of());
		sri.autorizaciones.add(autorizada());
		Factura nueva = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThat(nueva.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(nueva.numero()).isEqualTo("001-001-000000002");
	}

	@Test
	void conElSriCaidoQuedaEnErrorYSePuedeReintentar() {
		sri.sriCaido = true;
		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThat(f.estado()).isEqualTo(Factura.ERROR);
		assertThat(f.mensajes()).contains("sin conexión");
		assertThat(f.xml()).as("ya queda firmada y guardada").isNotBlank();

		sri.sriCaido = false;
		sri.autorizaciones.add(autorizada());
		Factura reintentada = useCase.reintentar(f.idfactura());
		assertThat(reintentada.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(reintentada.numero()).as("mismo numero").isEqualTo(f.numero());
		assertThat(facturas.datos).hasSize(1);
	}

	@Test
	void siElSriAunProcesaQuedaEnviadaYDespuesSeAutoriza() {
		// 3 consultas sin respuesta
		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThat(f.estado()).isEqualTo(Factura.ENVIADA);
		assertThat(sri.consultas).isEqualTo(3);

		sri.autorizaciones.add(autorizada());
		assertThat(useCase.reintentar(f.idfactura()).estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(sri.enviados).as("no se vuelve a enviar").isEqualTo(1);
	}

	@Test
	void noAutorizadoQuedaRechazadaConLosMensajes() {
		sri.autorizaciones.add(new RespuestaAutorizacion("NO AUTORIZADO", null, null,
				List.of(new MensajeSri("39", "FIRMA INVALIDA", null, "ERROR"))));
		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThat(f.estado()).isEqualTo(Factura.RECHAZADA);
		assertThat(f.mensajes()).contains("FIRMA INVALIDA");
	}

	@Test
	void unaCuentaConFacturaAutorizadaNoSeFacturaDeNuevo() {
		sri.autorizaciones.add(autorizada());
		useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThatThrownBy(() -> useCase.facturarCuenta(10, consumidorFinal(), "c"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("ya tiene la factura");
	}

	@Test
	void noSeReintentaUnaAutorizadaNiUnaRechazada() {
		sri.autorizaciones.add(autorizada());
		Factura ok = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThatThrownBy(() -> useCase.reintentar(ok.idfactura())).isInstanceOf(BusinessException.class);

		sri.recepcion = new RespuestaRecepcion("DEVUELTA", List.of(new MensajeSri("35", "x", null, "ERROR")));
		var cuentaDiez = cuentas.buscarPorId(10);
		var pedidosDiez = pedidos.listarPorCuenta(10);
		var pagosDiez = pagos.listarPorCuenta(10);
		when(cuentas.buscarPorId(12)).thenReturn(cuentaDiez);
		when(pedidos.listarPorCuenta(12)).thenReturn(pedidosDiez);
		when(pagos.listarPorCuenta(12)).thenReturn(pagosDiez);
		Factura mala = useCase.facturarCuenta(12, consumidorFinal(), "c");
		assertThatThrownBy(() -> useCase.reintentar(mala.idfactura())).isInstanceOf(BusinessException.class)
				.hasMessageContaining("rechazó");
	}

	// ───────────── Correo ─────────────

	@Test
	void alAutorizarseSeEnviaSoloPorCorreoSiElClienteTieneCorreo() {
		sri.autorizaciones.add(autorizada());
		Factura f = useCase.facturarCuenta(10, new DatosComprador("1710034065", "Juan Pérez", "juan@correo.com", null, null), "c");

		assertThat(f.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(f.correoEnviado()).isNotNull();
		assertThat(f.correoError()).isNull();
		assertThat(correo.enviados).hasSize(1);
		assertThat(correo.enviados.get(0)[0]).isEqualTo("La Choza");
		assertThat(correo.enviados.get(0)[1]).isEqualTo("juan@correo.com");
		assertThat(correo.enviados.get(0)[2]).contains("001-001-000000001").contains("La Choza");
		assertThat(correo.enviados.get(0)[3]).contains("Juan Pérez").contains("$4.00");
		var adjuntos = correo.adjuntos.get(0);
		assertThat(adjuntos).extracting(IEnviadorCorreo.Adjunto::nombre)
				.containsExactly("factura-001-001-000000001.pdf", "factura-001-001-000000001.xml");
		assertThat(new String(adjuntos.get(1).contenido())).contains("<estado>AUTORIZADO</estado>").contains("<![CDATA[");
	}

	@Test
	void sinCorreoDelClienteNoSeEnviaNada() {
		sri.autorizaciones.add(autorizada());
		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThat(f.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(f.correoEnviado()).isNull();
		assertThat(correo.enviados).isEmpty();
	}

	@Test
	void conElCorreoSinConfigurarLaFacturaIgualQuedaAutorizada() {
		correo.configurado = false;
		sri.autorizaciones.add(autorizada());
		Factura f = useCase.facturarCuenta(10, new DatosComprador("1710034065", "Ana", "ana@correo.com", null, null), "c");
		assertThat(f.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(f.correoEnviado()).isNull();
	}

	@Test
	void siElCorreoFallaLaFacturaSigueAutorizadaYSeGuardaElMotivo() {
		correo.falla = true;
		sri.autorizaciones.add(autorizada());
		Factura f = useCase.facturarCuenta(10, new DatosComprador("1710034065", "Ana", "ana@correo.com", null, null), "c");
		assertThat(f.estado()).isEqualTo(Factura.AUTORIZADA);
		assertThat(f.correoEnviado()).isNull();
		assertThat(f.correoError()).contains("buzón no existe");
	}

	@Test
	void sePuedeEnviarManualmenteACualquierCorreoYSeGuardaEnLaFactura() {
		sri.autorizaciones.add(autorizada());
		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "c");

		Factura enviada = useCase.enviarPorCorreo(f.idfactura(), " otro@correo.com ");

		assertThat(correo.enviados.get(0)[1]).isEqualTo("otro@correo.com");
		assertThat(enviada.email()).isEqualTo("otro@correo.com");
		assertThat(enviada.correoEnviado()).isNotNull();
	}

	@Test
	void unReenvioDespuesDeUnFalloLimpiaElError() {
		correo.falla = true;
		sri.autorizaciones.add(autorizada());
		Factura f = useCase.facturarCuenta(10, new DatosComprador("1710034065", "Ana", "ana@correo.com", null, null), "c");
		assertThat(f.correoError()).isNotNull();

		correo.falla = false;
		Factura ok = useCase.enviarPorCorreo(f.idfactura(), null);
		assertThat(ok.correoEnviado()).isNotNull();
		assertThat(ok.correoError()).isNull();
	}

	@Test
	void elEnvioManualValidaElEstadoElCorreoYLaConfiguracion() {
		// no autorizada
		sri.sriCaido = true;
		Factura pendiente = useCase.facturarCuenta(10, consumidorFinal(), "c");
		assertThatThrownBy(() -> useCase.enviarPorCorreo(pendiente.idfactura(), "a@b.com"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("autorizada");

		// autorizada
		sri.sriCaido = false;
		sri.autorizaciones.add(autorizada());
		Factura ok = useCase.reintentar(pendiente.idfactura());
		assertThat(ok.estado()).isEqualTo(Factura.AUTORIZADA);

		assertThatThrownBy(() -> useCase.enviarPorCorreo(ok.idfactura(), null))
				.isInstanceOf(BusinessException.class).hasMessageContaining("correo del cliente");
		assertThatThrownBy(() -> useCase.enviarPorCorreo(ok.idfactura(), "no-es-correo"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("no es válido");
		correo.configurado = false;
		assertThatThrownBy(() -> useCase.enviarPorCorreo(ok.idfactura(), "a@b.com"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("MAIL_HOST");
		assertThat(correo.enviados).isEmpty();
	}

	@Test
	void laFormaDePagoSeTomaDeLosPagosReales() {
		var tarjeta = mock(Pago.class);
		when(tarjeta.getMetodo()).thenReturn("TARJETA");
		when(tarjeta.getMonto()).thenReturn(1.00);
		when(tarjeta.isAnulado()).thenReturn(false);
		var efectivo = mock(Pago.class);
		when(efectivo.getMetodo()).thenReturn("EFECTIVO");
		when(efectivo.getMonto()).thenReturn(3.00);
		when(efectivo.isAnulado()).thenReturn(false);
		when(pagos.listarPorCuenta(10)).thenReturn(List.of(efectivo, tarjeta));
		sri.autorizaciones.add(autorizada());

		Factura f = useCase.facturarCuenta(10, consumidorFinal(), "c");

		assertThat(f.xml()).contains("<formaPago>01</formaPago><total>3.00</total>")
				.contains("<formaPago>19</formaPago><total>1.00</total>");
	}
}
