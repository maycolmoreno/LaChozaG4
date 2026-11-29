package com.choza.consumochoza.service.impl;

import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.choza.consumochoza.modelo.dto.LineaNotaCreditoDTO;
import com.choza.consumochoza.modelo.dto.NotaCreditoDTO;
import com.choza.consumochoza.service.INotaCreditoService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.netty.http.client.HttpClientRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotaCreditoServiceImpl implements INotaCreditoService {

    private static final Duration CORTO = Duration.ofSeconds(10);
    /** Emitir o reintentar habla con el SRI (puede tardar varios segundos): se espera bastante mas. */
    private static final Duration LARGO = Duration.ofSeconds(70);

    private final WebClient webClient;

    @Override
    public List<LineaNotaCreditoDTO> lineas(int idFactura) {
        try {
            return webClient.get().uri("/facturas/{id}/lineas-nc", idFactura).retrieve()
                    .bodyToMono(new ParameterizedTypeReference<List<LineaNotaCreditoDTO>>() { }).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudieron cargar las líneas de la factura.", e);
        }
    }

    @Override
    public NotaCreditoDTO emitir(int idFactura, String motivo, List<Map<String, Integer>> items) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("motivo", motivo);
        cuerpo.put("items", items == null ? List.of() : items);
        try {
            return webClient.post().uri("/facturas/{id}/nota-credito", idFactura)
                    .httpRequest(r -> ((HttpClientRequest) r.getNativeRequest()).responseTimeout(LARGO.minusSeconds(5)))
                    .contentType(MediaType.APPLICATION_JSON).bodyValue(cuerpo)
                    .retrieve().bodyToMono(NotaCreditoDTO.class).block(LARGO);
        } catch (Exception e) {
            log.warn("No se pudo emitir la nota de crédito de la factura {}: {}", idFactura, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo emitir la nota de crédito.", e);
        }
    }

    @Override
    public List<NotaCreditoDTO> listar(LocalDate fecha) {
        try {
            return webClient.get().uri(b -> b.path("/notas-credito").queryParam("fecha", fecha).build())
                    .retrieve().bodyToMono(new ParameterizedTypeReference<List<NotaCreditoDTO>>() { }).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudieron cargar las notas de crédito.", e);
        }
    }

    @Override
    public NotaCreditoDTO obtener(int idNota) {
        try {
            return webClient.get().uri("/notas-credito/{id}", idNota).retrieve().bodyToMono(NotaCreditoDTO.class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo cargar la nota de crédito.", e);
        }
    }

    @Override
    public NotaCreditoDTO reintentar(int idNota) {
        try {
            return webClient.post().uri("/notas-credito/{id}/reintentar", idNota)
                    .httpRequest(r -> ((HttpClientRequest) r.getNativeRequest()).responseTimeout(LARGO.minusSeconds(5)))
                    .retrieve().bodyToMono(NotaCreditoDTO.class).block(LARGO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo reintentar la nota de crédito.", e);
        }
    }

    @Override
    public NotaCreditoDTO enviarCorreo(int idNota, String correo) {
        try {
            return webClient.post().uri("/notas-credito/{id}/enviar-correo", idNota)
                    .httpRequest(r -> ((HttpClientRequest) r.getNativeRequest()).responseTimeout(Duration.ofSeconds(40)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("correo", correo == null ? "" : correo.trim()))
                    .retrieve().bodyToMono(NotaCreditoDTO.class).block(Duration.ofSeconds(45));
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo enviar la nota de crédito por correo.", e);
        }
    }

    @Override
    public byte[] pdf(int idNota) {
        try {
            return webClient.get().uri("/notas-credito/{id}/ride.pdf", idNota).accept(MediaType.APPLICATION_PDF)
                    .retrieve().bodyToMono(byte[].class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo generar el PDF de la nota de crédito.", e);
        }
    }

    @Override
    public String xml(int idNota) {
        try {
            return webClient.get().uri("/notas-credito/{id}/xml", idNota).accept(MediaType.APPLICATION_XML)
                    .retrieve().bodyToMono(String.class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo cargar el XML de la nota de crédito.", e);
        }
    }
}
