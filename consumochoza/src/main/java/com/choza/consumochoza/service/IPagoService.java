package com.choza.consumochoza.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.choza.consumochoza.modelo.dto.ComprobanteDTO;
import com.choza.consumochoza.modelo.dto.DropboxEstadoDTO;
import com.choza.consumochoza.modelo.dto.PagoDTO;

public interface IPagoService {

    PagoDTO registrarPago(int idCuenta, double monto, String metodo, String referencia, String usuario);

    /** Registra un pago con propina (voluntaria: no reduce el saldo de la cuenta). */
    PagoDTO registrarPago(int idCuenta, double monto, double propina, String metodo, String referencia, String usuario);

    /** Lineas de la cuenta con sus unidades pendientes de pago. */
    java.util.List<com.choza.consumochoza.modelo.dto.ItemPendienteDTO> listarItemsPendientes(int idCuenta);

    /** Cobra unidades concretas de la cuenta; el monto lo recalcula la API como la suma de cantidad x precio. */
    PagoDTO registrarPagoPorItems(int idCuenta, java.util.List<java.util.Map<String, Integer>> items, double monto,
            double propina, String metodo, String referencia, String usuario);

    List<PagoDTO> listarPorCuenta(int idCuenta);

    ComprobanteDTO subirComprobante(int idCuenta, int idPago, MultipartFile archivo, String usuario);

    ComprobanteDTO obtenerComprobante(int idCuenta, int idPago);

    DropboxEstadoDTO obtenerEstadoDropbox(int idCuenta);
}
