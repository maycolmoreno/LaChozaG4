package com.choza.consumochoza.modelo.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;

/** Estado de la firma electronica (nunca trae el archivo ni la clave). */
@Data
public class EstadoFirmaDTO {

    private boolean configurada;
    /** BASE_DE_DATOS (cargada en el sistema), ENTORNO (variables del servidor) o NINGUNA */
    private String origen;
    private String titular;
    private LocalDate validoDesde;
    private LocalDate validoHasta;
    private long diasParaVencer;
    private boolean vencida;
    private String subidaPor;
    private LocalDateTime fecha;

    /** Vigente pero vence pronto (menos de 30 dias). */
    public boolean isPorVencer() {
        return configurada && !vencida && "BASE_DE_DATOS".equals(origen) && diasParaVencer <= 30;
    }
}
