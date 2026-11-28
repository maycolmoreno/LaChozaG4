package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.Cliente;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Mesa;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.repositorios.IClienteRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

@ExtendWith(MockitoExtension.class)
class CuentaUseCaseImplTest {

    @Mock private ICuentaRepositorio repositorio;
    @Mock private IPedidoRepositorio pedidoRepositorio;
    @Mock private IClienteRepositorio clienteRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private PedidoHistorialService historialService;
    @Mock private IPagoRepositorio pagoRepositorio;
    @Mock private IGestionStockServicio stockServicio;

    @InjectMocks private CuentaUseCaseImpl useCase;

    @Test
    void crearRechazaSiMesaYaTieneCuentaAbierta() {
        Mesa mesa = new Mesa(3, 7, 4, false, 1);
        Cliente cliente = new Cliente(2, "Cliente", "123", "", "", "", true);
        Cuenta existente = new Cuenta(5, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 0.0, mesa, cliente);
        Cuenta nueva = new Cuenta(0, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 0.0, mesa, cliente);

        when(repositorio.buscarAbiertaPorMesa(3)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> useCase.crear(nueva))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Ya existe una cuenta abierta");

        verify(repositorio, never()).guardar(org.mockito.ArgumentMatchers.any(Cuenta.class));
    }

    @Test
    void agregarPedidoRechazaPedidoDeMesaDistinta() {
        Mesa mesaCuenta = new Mesa(3, 7, 4, false, 1);
        Mesa mesaPedido = new Mesa(4, 8, 4, false, 1);
        Cliente cliente = new Cliente(2, "Cliente", "123", "", "", "", true);
        Cuenta cuenta = new Cuenta(5, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 0.0, mesaCuenta, cliente);
        Pedido pedido = new Pedido(9, LocalDateTime.now(), null, null, null, Pedido.ESTADO_PENDIENTE, null,
                null, mesaPedido, cliente, null, List.of());

        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuenta));
        when(pedidoRepositorio.buscarPorId(9)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> useCase.agregarPedido(5, 9))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("mesa distinta");

        verify(pedidoRepositorio, never()).actualizar(org.mockito.ArgumentMatchers.any(Pedido.class));
        verify(repositorio, never()).actualizar(org.mockito.ArgumentMatchers.any(Cuenta.class));
    }

    private Cuenta cuentaAbierta() {
        Mesa mesa = new Mesa(3, 7, 4, false, 1);
        Cliente cliente = new Cliente(2, "Cliente", "123", "", "", "", true);
        return new Cuenta(5, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 10.0, mesa, cliente);
    }

    @Test
    void noSePuedeMarcarPagadaManualmenteSinPasarPorPago() {
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuentaAbierta()));

        assertThatThrownBy(() -> useCase.cambiarEstado(5, Cuenta.ESTADO_PAGADA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("registrar el pago completo");

        verify(repositorio, never()).actualizar(any(Cuenta.class));
        verify(pedidoRepositorio, never()).actualizar(any(Pedido.class));
        verify(mesaRepositorio, never()).buscarPorId(anyInt());
    }

    @Test
    void noSePuedeAnularCuentaConPagosRegistrados() {
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuentaAbierta()));
        when(pagoRepositorio.totalPagadoCuenta(5)).thenReturn(4.0);

        assertThatThrownBy(() -> useCase.cambiarEstado(5, Cuenta.ESTADO_ANULADA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("pagos registrados");

        verify(repositorio, never()).actualizar(any(Cuenta.class));
        verify(stockServicio, never()).restaurar(any());
    }

    @Test
    void anularCancelaLosPedidosActivosYDevuelveSuStock() {
        Cuenta cuenta = cuentaAbierta();
        Pedido enCocina = new Pedido(9, LocalDateTime.now(), LocalDateTime.now(), null, null,
                Pedido.ESTADO_EN_COCINA, null, null, cuenta.getFkMesa(), cuenta.getFkCliente(), cuenta, List.of());

        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuenta));
        when(pedidoRepositorio.listarPorCuenta(5)).thenReturn(List.of(enCocina));
        when(pedidoRepositorio.actualizar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
        when(repositorio.actualizar(any(Cuenta.class))).thenAnswer(i -> i.getArgument(0));

        var anulada = useCase.cambiarEstado(5, Cuenta.ESTADO_ANULADA);

        assertThat(anulada.getEstado()).isEqualTo(Cuenta.ESTADO_ANULADA);
        verify(stockServicio).restaurar(enCocina.getDetalles());
        verify(pedidoRepositorio).actualizar(argThat(p -> Pedido.ESTADO_CANCELADO.equals(p.getEstado())));
    }

    // ───────── cerrarSinCobro: cuentas con total 0 ─────────

    private Pedido pedido(String estado, double precio, int cantidad, Cuenta cuenta) {
        var producto = new com.lachozag4.pisip.dominio.entidades.Producto(1, "Item", precio, 10, "", null, null, true, null);
        var detalle = new com.lachozag4.pisip.dominio.entidades.PedidoDetalle(0, producto, null, cantidad, precio);
        return new Pedido(9, LocalDateTime.now(), null, null, null, estado, null, null, cuenta.getFkMesa(),
                cuenta.getFkCliente(), cuenta, List.of(detalle));
    }

    private Cuenta cuentaSinTotal() {
        return cuentaAbierta().conTotal(0.0);
    }

    @Test
    void cerrarSinCobroAnulaUnaCuentaVaciaYLiberaLaMesa() {
        Cuenta cuenta = cuentaSinTotal();
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuenta));
        when(repositorio.actualizar(any(Cuenta.class))).thenAnswer(i -> i.getArgument(0));
        when(mesaRepositorio.buscarPorId(3)).thenReturn(Optional.of(cuenta.getFkMesa()));

        var cerrada = useCase.cerrarSinCobro(5);

        assertThat(cerrada.getEstado()).isEqualTo(Cuenta.ESTADO_ANULADA);
        assertThat(cerrada.getTotal()).isZero();
        verify(mesaRepositorio).actualizar(argThat(Mesa::getEstado)); // mesa libre
    }

    @Test
    void cerrarSinCobroDejaPagadaUnaCuentaConPedidosEntregadosDeCero() {
        Cuenta cuenta = cuentaSinTotal();
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuenta));
        when(pedidoRepositorio.listarPorCuenta(5))
                .thenReturn(List.of(pedido(Pedido.ESTADO_COMPLETADO, 0.0, 2, cuenta)));
        when(repositorio.actualizar(any(Cuenta.class))).thenAnswer(i -> i.getArgument(0));

        var cerrada = useCase.cerrarSinCobro(5);

        assertThat(cerrada.getEstado()).isEqualTo(Cuenta.ESTADO_PAGADA);
        verify(mesaRepositorio).buscarPorId(3);
    }

    @Test
    void cerrarSinCobroRechazaSiElConsumoRealTieneSaldoAunqueElTotalGuardadoSeaCero() {
        Cuenta cuenta = cuentaSinTotal(); // total guardado desfasado
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuenta));
        when(pedidoRepositorio.listarPorCuenta(5))
                .thenReturn(List.of(pedido(Pedido.ESTADO_COMPLETADO, 5.0, 2, cuenta)));

        assertThatThrownBy(() -> useCase.cerrarSinCobro(5))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("saldo de $10.00");

        verify(repositorio, never()).actualizar(any(Cuenta.class));
    }

    @Test
    void cerrarSinCobroRechazaSiHayPedidosSinCompletar() {
        Cuenta cuenta = cuentaSinTotal();
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuenta));
        when(pedidoRepositorio.listarPorCuenta(5))
                .thenReturn(List.of(pedido(Pedido.ESTADO_EN_COCINA, 0.0, 1, cuenta)));

        assertThatThrownBy(() -> useCase.cerrarSinCobro(5))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("sin completar");

        verify(repositorio, never()).actualizar(any(Cuenta.class));
    }

    @Test
    void cerrarSinCobroRechazaSiLaCuentaTienePagos() {
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(cuentaSinTotal()));
        when(pagoRepositorio.totalPagadoCuenta(5)).thenReturn(3.0);

        assertThatThrownBy(() -> useCase.cerrarSinCobro(5))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("pagos registrados");

        verify(repositorio, never()).actualizar(any(Cuenta.class));
    }

    @Test
    void cerrarSinCobroRechazaUnaCuentaYaCerrada() {
        Cuenta anulada = cuentaSinTotal().conEstado(Cuenta.ESTADO_ANULADA, LocalDateTime.now());
        when(repositorio.buscarPorId(5)).thenReturn(Optional.of(anulada));

        assertThatThrownBy(() -> useCase.cerrarSinCobro(5))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ya está cerrada");
    }
}
