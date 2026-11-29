package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import com.lachozag4.pisip.aplicacion.casosuso.resultado.DesgloseIvaResultado;

public interface IDesgloseIvaUseCase {

	/** Desglose de base e IVA por tarifa de los pedidos vigentes (no cancelados) de la cuenta. */
	DesgloseIvaResultado obtener(int idcuenta);
}
