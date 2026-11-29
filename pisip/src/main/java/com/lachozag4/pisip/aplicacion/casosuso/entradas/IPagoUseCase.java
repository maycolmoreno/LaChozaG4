package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import java.util.List;

import com.lachozag4.pisip.dominio.entidades.Pago;
import org.springframework.web.multipart.MultipartFile;

public interface IPagoUseCase {

	Pago registrarPago(int idcuenta, double monto, String metodo, String referencia, String usuario);

	/**
	 * Registra un pago con propina. La propina es voluntaria y no reduce el saldo de la cuenta: se registra
	 * con el pago y entra en la caja y en los reportes.
	 */
	Pago registrarPago(int idcuenta, double monto, double propina, String metodo, String referencia, String usuario);

	Pago registrarPagoConComprobante(int idcuenta, double monto, String metodo, String referencia, String usuario,
			MultipartFile archivo);

	/**
	 * Anula un pago (motivo obligatorio): deja de contar en la cuenta, la caja y los reportes. Solo pagos del turno
	 * de caja abierto. Si la cuenta estaba PAGADA se reabre y la mesa vuelve a ocuparse, para poder corregir
	 * el cobro, modificar o cancelar pedidos.
	 */
	Pago anularPago(int idcuenta, int idpago, String motivo, String usuario);

	List<Pago> listarPorCuenta(int idcuenta);

	double totalPagadoCuenta(int idcuenta);

	double saldoPendienteCuenta(int idcuenta);
}
