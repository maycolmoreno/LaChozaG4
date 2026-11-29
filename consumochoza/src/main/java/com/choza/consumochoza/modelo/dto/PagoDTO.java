package com.choza.consumochoza.modelo.dto;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class PagoDTO {

    private int idpago;
    private LocalDateTime fecha;
    private double monto;
    /** Propina voluntaria entregada con este pago; no reduce el saldo de la cuenta. */
    private double propina;
    private String metodo;
    private String referencia;
    private String usuario;
    private int idcuenta;
    private int idcaja;
    private double totalPagadoCuenta;
    private double saldoPendienteCuenta;
    /** true = pago anulado: se conserva como registro pero no cuenta para el saldo. */
    private boolean anulado;
    private String motivoAnulacion;
}
