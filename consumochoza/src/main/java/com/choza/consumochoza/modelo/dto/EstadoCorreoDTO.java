package com.choza.consumochoza.modelo.dto;

import lombok.Data;

/** Estado del correo (nunca trae la clave). */
@Data
public class EstadoCorreoDTO {

    private boolean configurado;
    /** BASE_DE_DATOS (configurado en el sistema), ENTORNO (variables del servidor) o NINGUNA */
    private String origen;
    private String host;
    private int puerto = 587;
    private String usuario;
    private boolean claveGuardada;
    private String remitente;
}
