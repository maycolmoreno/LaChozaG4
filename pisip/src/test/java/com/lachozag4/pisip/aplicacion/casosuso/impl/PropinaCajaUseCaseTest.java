package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.dominio.entidades.CajaTurno;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;

/** Las propinas cobradas con los pagos pasan por la caja: el cierre las espera. */
@ExtendWith(MockitoExtension.class)
class PropinaCajaUseCaseTest {

    @Mock private ICajaTurnoRepositorio cajaRepositorio;
    @Mock private IPagoRepositorio pagoRepositorio;

    @InjectMocks private CajaUseCaseImpl useCase;

    @Test
    void elCierreDeCajaEsperaLasPropinasCobradasEnElTurno() {
        var abierta = new CajaTurno(5, LocalDateTime.now(), null, 10.0, null, null, null,
                CajaTurno.ESTADO_ABIERTA, "cajero", null, null);
        when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.of(abierta));
        when(pagoRepositorio.totalPagadoCaja(5)).thenReturn(50.0);
        when(pagoRepositorio.totalPropinasCaja(5)).thenReturn(4.0);
        when(cajaRepositorio.guardar(any(CajaTurno.class))).thenAnswer(i -> i.getArgument(0));

        useCase.cerrarCaja(64.0, "cajero", null);

        var captor = ArgumentCaptor.forClass(CajaTurno.class);
        verify(cajaRepositorio).guardar(captor.capture());
        // 10 de apertura + 50 de pagos + 4 de propinas
        assertThat(captor.getValue().getMontoEsperadoCierre()).isEqualTo(64.0);
        assertThat(captor.getValue().getDiferencia()).isZero();
    }
}
