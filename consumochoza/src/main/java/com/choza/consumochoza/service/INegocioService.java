package com.choza.consumochoza.service;

import com.choza.consumochoza.modelo.dto.NegocioDTO;

public interface INegocioService {

    /** Ajustes vigentes (con cache corta); nunca devuelve null: si el API no responde usa los ultimos conocidos. */
    NegocioDTO obtener();

    NegocioDTO actualizar(NegocioDTO negocio);
}
