package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import java.time.LocalDate;
import java.util.List;

import com.lachozag4.pisip.dominio.entidades.NotaCredito;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.LineaDisponible;

public interface INotaCreditoUseCase {

	/** Linea de la factura y cuantas unidades se acreditan (linea desde 1). */
	record ItemAcreditar(int linea, int cantidad) {
	}

	/** Lo que queda por acreditar de cada linea de la factura. */
	List<LineaDisponible> lineasDisponibles(int idfactura);

	/**
	 * Emite la nota de credito de una factura autorizada y la envia al SRI. Sin items acredita todo lo que falte.
	 */
	NotaCredito emitir(int idfactura, List<ItemAcreditar> items, String motivo, String usuario);

	/** Reenvia una nota que no llego al SRI o consulta la autorizacion de una ya enviada. */
	NotaCredito reintentar(int idnota);

	NotaCredito obtener(int idnota);

	List<NotaCredito> listarPorFactura(int idfactura);

	List<NotaCredito> listarPorFecha(LocalDate fecha);

	/** Envia por correo la nota autorizada (PDF y XML autorizado). Sin correo de destino usa el de la factura. */
	NotaCredito enviarPorCorreo(int idnota, String correoDestino);

	byte[] generarRide(int idnota);
}
