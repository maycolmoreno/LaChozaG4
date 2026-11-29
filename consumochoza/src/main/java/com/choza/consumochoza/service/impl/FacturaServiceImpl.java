package com.choza.consumochoza.service.impl;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.choza.consumochoza.modelo.dto.FacturaDTO;
import com.choza.consumochoza.service.IFacturaService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.netty.http.client.HttpClientRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacturaServiceImpl implements IFacturaService {

    private static final Duration CORTO = Duration.ofSeconds(10);
    /** Emitir o reintentar habla con el SRI (puede tardar varios segundos): se espera bastante mas. */
    private static final Duration LARGO = Duration.ofSeconds(70);

    private final WebClient webClient;

    @Override
    public FacturaDTO facturar(int idCuenta, Map<String, String> datos) {
        try {
            return webClient.post().uri("/cuentas/{id}/factura", idCuenta)
                    .httpRequest(r -> ((HttpClientRequest) r.getNativeRequest()).responseTimeout(LARGO.minusSeconds(5)))
                    .contentType(MediaType.APPLICATION_JSON).bodyValue(datos)
                    .retrieve().bodyToMono(FacturaDTO.class).block(LARGO);
        } catch (Exception e) {
            log.warn("No se pudo facturar la cuenta {}: {}", idCuenta, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo emitir la factura.", e);
        }
    }

    @Override
    public List<FacturaDTO> listar(LocalDate fecha) {
        try {
            return webClient.get().uri(b -> b.path("/facturas").queryParam("fecha", fecha).build())
                    .retrieve().bodyToMono(new ParameterizedTypeReference<List<FacturaDTO>>() { }).block(CORTO);
        } catch (Exception e) {
            log.warn("No se pudieron listar las facturas: {}", e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudieron cargar las facturas.", e);
        }
    }

    @Override
    public FacturaDTO obtener(int idFactura) {
        try {
            return webClient.get().uri("/facturas/{id}", idFactura).retrieve().bodyToMono(FacturaDTO.class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo cargar la factura.", e);
        }
    }

    @Override
    public FacturaDTO reintentar(int idFactura) {
        try {
            return webClient.post().uri("/facturas/{id}/reintentar", idFactura)
                    .httpRequest(r -> ((HttpClientRequest) r.getNativeRequest()).responseTimeout(LARGO.minusSeconds(5)))
                    .retrieve().bodyToMono(FacturaDTO.class).block(LARGO);
        } catch (Exception e) {
            log.warn("No se pudo reintentar la factura {}: {}", idFactura, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo reintentar la factura.", e);
        }
    }

    @Override
    public FacturaDTO enviarCorreo(int idFactura, String correo) {
        try {
            return webClient.post().uri("/facturas/{id}/enviar-correo", idFactura)
                    .httpRequest(r -> ((HttpClientRequest) r.getNativeRequest()).responseTimeout(Duration.ofSeconds(40)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("correo", correo == null ? "" : correo.trim()))
                    .retrieve().bodyToMono(FacturaDTO.class).block(Duration.ofSeconds(45));
        } catch (Exception e) {
            log.warn("No se pudo enviar la factura {} por correo: {}", idFactura, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo enviar la factura por correo.", e);
        }
    }

    @Override
    public byte[] pdf(int idFactura) {
        try {
            return webClient.get().uri("/facturas/{id}/ride.pdf", idFactura).accept(MediaType.APPLICATION_PDF)
                    .retrieve().bodyToMono(byte[].class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo generar el PDF de la factura.", e);
        }
    }

    @Override
    public String xml(int idFactura) {
        try {
            return webClient.get().uri("/facturas/{id}/xml", idFactura).accept(MediaType.APPLICATION_XML)
                    .retrieve().bodyToMono(String.class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo cargar el XML de la factura.", e);
        }
    }
}
