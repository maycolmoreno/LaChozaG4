package com.choza.consumochoza.service.impl;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import com.choza.consumochoza.modelo.dto.EstadoCorreoDTO;
import com.choza.consumochoza.modelo.dto.EstadoFirmaDTO;
import com.choza.consumochoza.service.IConfiguracionFacturacionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.netty.http.client.HttpClientRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConfiguracionFacturacionServiceImpl implements IConfiguracionFacturacionService {

    private static final Duration CORTO = Duration.ofSeconds(10);
    /** El correo de prueba espera la respuesta del servidor SMTP. */
    private static final Duration LARGO = Duration.ofSeconds(40);

    private final WebClient webClient;

    @Override
    public EstadoFirmaDTO estadoFirma() {
        try {
            return webClient.get().uri("/configuracion/firma").retrieve().bodyToMono(EstadoFirmaDTO.class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo consultar la firma electrónica.", e);
        }
    }

    @Override
    public EstadoFirmaDTO guardarFirma(byte[] archivo, String nombreArchivo, String clave) {
        MultipartBodyBuilder cuerpo = new MultipartBodyBuilder();
        cuerpo.part("archivo", new ByteArrayResource(archivo) {
            @Override
            public String getFilename() {
                return nombreArchivo == null || nombreArchivo.isBlank() ? "firma.p12" : nombreArchivo;
            }
        }).contentType(MediaType.APPLICATION_OCTET_STREAM);
        cuerpo.part("clave", clave == null ? "" : clave);
        try {
            return webClient.post().uri("/configuracion/firma").contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(BodyInserters.fromMultipartData(cuerpo.build()))
                    .retrieve().bodyToMono(EstadoFirmaDTO.class).block(CORTO);
        } catch (Exception e) {
            // no se registra el detalle: el cuerpo de la peticion lleva la clave de la firma
            log.warn("No se pudo guardar la firma electrónica");
            throw ApiErrorUtil.toApiException("No se pudo guardar la firma electrónica.", e);
        }
    }

    @Override
    public void eliminarFirma() {
        try {
            webClient.delete().uri("/configuracion/firma").retrieve().toBodilessEntity().block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo quitar la firma electrónica.", e);
        }
    }

    @Override
    public EstadoCorreoDTO estadoCorreo() {
        try {
            return webClient.get().uri("/configuracion/correo").retrieve().bodyToMono(EstadoCorreoDTO.class).block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo consultar el correo.", e);
        }
    }

    @Override
    public EstadoCorreoDTO guardarCorreo(String host, int puerto, String usuario, String clave, String remitente) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("host", host);
        cuerpo.put("puerto", puerto);
        cuerpo.put("usuario", usuario);
        cuerpo.put("clave", clave);
        cuerpo.put("remitente", remitente);
        try {
            return webClient.put().uri("/configuracion/correo").contentType(MediaType.APPLICATION_JSON).bodyValue(cuerpo)
                    .retrieve().bodyToMono(EstadoCorreoDTO.class).block(CORTO);
        } catch (Exception e) {
            log.warn("No se pudo guardar la configuración del correo");
            throw ApiErrorUtil.toApiException("No se pudo guardar la configuración del correo.", e);
        }
    }

    @Override
    public void eliminarCorreo() {
        try {
            webClient.delete().uri("/configuracion/correo").retrieve().toBodilessEntity().block(CORTO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo quitar la configuración del correo.", e);
        }
    }

    @Override
    public void probarCorreo(String destino) {
        try {
            webClient.post().uri("/configuracion/correo/probar")
                    .httpRequest(r -> ((HttpClientRequest) r.getNativeRequest()).responseTimeout(LARGO.minusSeconds(5)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("destino", destino == null ? "" : destino.trim()))
                    .retrieve().toBodilessEntity().block(LARGO);
        } catch (Exception e) {
            throw ApiErrorUtil.toApiException("No se pudo enviar el correo de prueba.", e);
        }
    }
}
