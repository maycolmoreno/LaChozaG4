package com.choza.consumochoza.service.impl;

import java.time.Duration;

import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.choza.consumochoza.modelo.dto.NegocioDTO;
import com.choza.consumochoza.service.INegocioService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class NegocioServiceImpl implements INegocioService {

    private static final String ENDPOINT = "/negocio";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final long VIGENCIA_MS = 60_000;

    private final WebClient webClient;

    private volatile NegocioDTO cache;
    private volatile long cargadoEn;

    @Override
    public NegocioDTO obtener() {
        var actual = cache;
        if (actual != null && System.currentTimeMillis() - cargadoEn < VIGENCIA_MS) {
            return actual;
        }
        try {
            var nuevo = webClient.get().uri(ENDPOINT).retrieve().bodyToMono(NegocioDTO.class).block(TIMEOUT);
            if (nuevo != null) {
                guardarEnCache(nuevo);
                return nuevo;
            }
        } catch (Exception e) {
            log.warn("No se pudieron leer los ajustes del negocio: {}", e.getMessage());
        }
        return actual != null ? actual : new NegocioDTO();
    }

    @Override
    public NegocioDTO actualizar(NegocioDTO negocio) {
        NegocioDTO guardado;
        try {
            guardado = webClient.put().uri(ENDPOINT).bodyValue(negocio).retrieve()
                    .bodyToMono(NegocioDTO.class).block(TIMEOUT);
        } catch (Exception e) {
            log.warn("No se pudieron guardar los ajustes del negocio: {}", e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudieron guardar los ajustes del negocio.", e);
        }
        if (guardado != null) {
            guardarEnCache(guardado);
        }
        return guardado;
    }

    private void guardarEnCache(NegocioDTO n) {
        cache = n;
        cargadoEn = System.currentTimeMillis();
    }
}
