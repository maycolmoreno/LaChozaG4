package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Mesa;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

/** "Dada de baja" (activa) es independiente de "libre/ocupada" (estado). */
@ExtendWith(MockitoExtension.class)
class MesaUseCaseImplTest {

    @Mock private IMesaRepositorio repositorio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private IPedidoRepositorio pedidoRepositorio;

    @InjectMocks private MesaUseCaseImpl useCase;

    private static Mesa mesa(int id, int numero, boolean libre, boolean activa) {
        return new Mesa(id, numero, 4, libre, 1, activa);
    }

    @Test
    void eliminarDaDeBajaSinConvertirLaMesaEnOcupada() {
        Mesa libre = mesa(3, 7, true, true);
        when(repositorio.buscarPorId(3)).thenReturn(Optional.of(libre));

        useCase.eliminar(3);

        // Queda inactiva y conserva estado = libre (antes quedaba estado = false, igual que ocupada)
        verify(repositorio).guardar(argThat(m -> !m.isActiva() && m.getEstado()));
    }

    @Test
    void noSeEliminaUnaMesaConCuentaAbierta() {
        Mesa ocupada = mesa(3, 7, false, true);
        when(repositorio.buscarPorId(3)).thenReturn(Optional.of(ocupada));
        when(cuentaRepositorio.buscarAbiertaPorMesa(3)).thenReturn(Optional.of(
                new Cuenta(5, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 0.0, ocupada, null)));

        assertThatThrownBy(() -> useCase.eliminar(3))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("consumo en curso");

        verify(repositorio, never()).guardar(any(Mesa.class));
    }

    @Test
    void noSeEliminaUnaMesaConPedidosActivos() {
        when(repositorio.buscarPorId(3)).thenReturn(Optional.of(mesa(3, 7, false, true)));
        when(pedidoRepositorio.existePedidoActivoPorMesa(3, 0)).thenReturn(true);

        assertThatThrownBy(() -> useCase.eliminar(3))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("consumo en curso");

        verify(repositorio, never()).guardar(any(Mesa.class));
    }

    @Test
    void mesaMarcadaOcupadaPeroSinConsumoRealSiSePuedeEliminar() {
        // Caso heredado: mesa "eliminada" antes de este cambio, que quedo con estado = false
        when(repositorio.buscarPorId(3)).thenReturn(Optional.of(mesa(3, 7, false, true)));

        useCase.eliminar(3);

        verify(repositorio).guardar(argThat(m -> !m.isActiva()));
    }

    @Test
    void eliminarUnaMesaYaDadaDeBajaNoHaceNada() {
        when(repositorio.buscarPorId(3)).thenReturn(Optional.of(mesa(3, 7, true, false)));

        useCase.eliminar(3);

        verify(repositorio, never()).guardar(any(Mesa.class));
    }

    @Test
    void crearRechazaNumeroDeUnaMesaActiva() {
        when(repositorio.buscarPorNumero(7)).thenReturn(Optional.of(mesa(3, 7, true, true)));

        assertThatThrownBy(() -> useCase.crear(mesa(0, 7, true, true)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Ya existe una mesa");

        verify(repositorio, never()).guardar(any(Mesa.class));
    }

    @Test
    void crearReactivaUnaMesaDadaDeBajaConElMismoNumero() {
        when(repositorio.buscarPorNumero(7)).thenReturn(Optional.of(mesa(3, 7, false, false)));
        when(repositorio.guardar(any(Mesa.class))).thenAnswer(i -> i.getArgument(0));

        var nueva = new Mesa(0, 7, 6, true, 2, true);
        var resultado = useCase.crear(nueva);

        // Reutiliza el registro (numero unico), activa y libre, con los datos nuevos
        assertThat(resultado.getIdmesa()).isEqualTo(3);
        assertThat(resultado.isActiva()).isTrue();
        assertThat(resultado.getEstado()).isTrue();
        assertThat(resultado.getCapacidad()).isEqualTo(6);
        assertThat(resultado.getIdcomedor()).isEqualTo(2);
    }

    @Test
    void actualizarConservaLaBajaDeLaMesa() {
        when(repositorio.buscarPorId(3)).thenReturn(Optional.of(mesa(3, 7, true, false)));
        when(repositorio.guardar(any(Mesa.class))).thenAnswer(i -> i.getArgument(0));

        var resultado = useCase.actualizar(3, new Mesa(0, 7, 8, true, 1, true));

        assertThat(resultado.isActiva()).isFalse(); // no se "revive" desde la edicion
        assertThat(resultado.getCapacidad()).isEqualTo(8);
    }

    @Test
    void noSeBuscaConsumoSiLaMesaNoExiste() {
        when(repositorio.buscarPorId(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.eliminar(99))
                .isInstanceOf(com.lachozag4.pisip.aplicacion.excepciones.NotFoundException.class);

        verify(cuentaRepositorio, never()).buscarAbiertaPorMesa(anyInt());
    }
}
