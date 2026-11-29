package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import java.time.LocalDate;
import java.util.List;

import com.lachozag4.pisip.dominio.entidades.Factura;

public interface IFacturaUseCase {

	/** Datos del cliente para la factura. Sin identificacion se factura a consumidor final. */
	record DatosComprador(String identificacion, String razonSocial, String email, String direccion, String telefono) {
	}

	/** Emite la factura de una cuenta ya cobrada: la firma, la envia al SRI y consulta su autorizacion. */
	Factura facturarCuenta(int idcuenta, DatosComprador comprador, String usuario);

	/** Reenvia una factura que no llego al SRI o consulta la autorizacion de una ya enviada. */
	Factura reintentar(int idfactura);

	Factura obtener(int idfactura);

	/** Factura mas reciente de la cuenta (null si no tiene). */
	Factura obtenerDeCuenta(int idcuenta);

	List<Factura> listarPorFecha(LocalDate fecha);
}
