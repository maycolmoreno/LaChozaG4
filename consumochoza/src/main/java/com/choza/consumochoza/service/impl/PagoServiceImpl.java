package com.choza.consumochoza.service.impl;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.multipart.MultipartFile;

import com.choza.consumochoza.modelo.dto.ComprobanteDTO;
import com.choza.consumochoza.modelo.dto.DropboxEstadoDTO;
import com.choza.consumochoza.modelo.dto.PagoDTO;
import com.choza.consumochoza.service.ApiClientException;
import com.choza.consumochoza.service.IPagoService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PagoServiceImpl implements IPagoService {

    private final WebClient webClient;
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @Override
    public PagoDTO registrarPago(int idCuenta, double monto, String metodo, String referencia, String usuario) {
        return registrarPago(idCuenta, monto, 0.0, metodo, referencia, usuario);
    }

    @Override
    public PagoDTO registrarPago(int idCuenta, double monto, double propina, String metodo, String referencia,
            String usuario) {
        Map<String, Object> body = Map.of(
                "monto", monto,
                "propina", propina,
                "metodo", metodo,
                "referencia", referencia == null ? "" : referencia,
                "usuario", usuario
        );

        try {
            return webClient.post()
                    .uri("/cuentas/{idCuenta}/pagos", idCuenta)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(PagoDTO.class)
                    .block(TIMEOUT);
        } catch (Exception e) {
            log.warn("No se pudo registrar pago para cuenta {}: {}", idCuenta, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo registrar el pago.", e);
        }
    }

    @Override
    public List<com.choza.consumochoza.modelo.dto.ItemPendienteDTO> listarItemsPendientes(int idCuenta) {
        try {
            return webClient.get()
                    .uri("/cuentas/{idCuenta}/pagos/items-pendientes", idCuenta)
                    .retrieve()
                    .bodyToMono(new org.springframework.core.ParameterizedTypeReference<
                            List<com.choza.consumochoza.modelo.dto.ItemPendienteDTO>>() {})
                    .block(TIMEOUT);
        } catch (Exception e) {
            log.warn("No se pudieron cargar los productos de la cuenta {}: {}", idCuenta, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudieron cargar los productos de la cuenta.", e);
        }
    }

    @Override
    public PagoDTO registrarPagoPorItems(int idCuenta, List<Map<String, Integer>> items, double monto, double propina,
            String metodo, String referencia, String usuario) {
        Map<String, Object> body = Map.of(
                "monto", monto,
                "propina", propina,
                "metodo", metodo,
                "referencia", referencia == null ? "" : referencia,
                "usuario", usuario,
                "items", items
        );

        try {
            return webClient.post()
                    .uri("/cuentas/{idCuenta}/pagos", idCuenta)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(PagoDTO.class)
                    .block(TIMEOUT);
        } catch (Exception e) {
            log.warn("No se pudo registrar el pago por productos de la cuenta {}: {}", idCuenta, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo registrar el pago.", e);
        }
    }

    @Override
    public List<PagoDTO> listarPorCuenta(int idCuenta) {
        try {
            return webClient.get()
                    .uri("/cuentas/{idCuenta}/pagos", idCuenta)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<List<PagoDTO>>() {})
                    .block(TIMEOUT);
        } catch (Exception e) {
            log.error("Error al listar pagos de cuenta {}: {}", idCuenta, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo cargar los pagos de la cuenta.", e);
        }
    }

    @Override
    public ComprobanteDTO subirComprobante(int idCuenta, int idPago, MultipartFile archivo, String usuario) {
        try {
            MultipartBodyBuilder bodyBuilder = new MultipartBodyBuilder();
            bodyBuilder.part("archivo", new NamedByteArrayResource(archivo.getBytes(), archivo.getOriginalFilename()))
                    .contentType(resolveMediaType(archivo));
            bodyBuilder.part("usuario", usuario);

            return webClient.post()
                    .uri("/cuentas/{idCuenta}/pagos/{idPago}/comprobante", idCuenta, idPago)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .bodyValue(bodyBuilder.build())
                    .retrieve()
                    .bodyToMono(ComprobanteDTO.class)
                    .block(TIMEOUT);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer el archivo del comprobante.", e);
        } catch (ApiClientException e) {
            throw e;
        } catch (Exception e) {
            log.warn("No se pudo subir comprobante del pago {}: {}", idPago, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo subir el comprobante.", e);
        }
    }

    @Override
    public ComprobanteDTO obtenerComprobante(int idCuenta, int idPago) {
        try {
            return webClient.get()
                    .uri("/cuentas/{idCuenta}/pagos/{idPago}/comprobante", idCuenta, idPago)
                    .retrieve()
                    .bodyToMono(ComprobanteDTO.class)
                    .block(TIMEOUT);
        } catch (WebClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                return null;
            }
            throw ex;
        }
    }

    @Override
    public DropboxEstadoDTO obtenerEstadoDropbox(int idCuenta) {
        try {
            return webClient.get()
                    .uri("/cuentas/{idCuenta}/pagos/dropbox/estado", idCuenta)
                    .retrieve()
                    .bodyToMono(DropboxEstadoDTO.class)
                    .block(TIMEOUT);
        } catch (WebClientResponseException ex) {
            var estado = new DropboxEstadoDTO();
            estado.setDisponible(false);
            String mensaje = ApiErrorUtil.extractMessage(ex.getResponseBodyAsString());
            estado.setMensaje(mensaje == null || mensaje.isBlank()
                    ? "Dropbox no disponible en este momento."
                    : mensaje);
            return estado;
        } catch (Exception ex) {
            log.warn("No se pudo consultar el estado de Dropbox: {}", ex.getMessage());
            var estado = new DropboxEstadoDTO();
            estado.setDisponible(false);
            estado.setMensaje("No se pudo validar la conexion con Dropbox.");
            return estado;
        }
    }

    private static MediaType resolveMediaType(MultipartFile archivo) {
        String contentType = archivo.getContentType();
        if (contentType == null || contentType.isBlank()) {
            return MediaType.IMAGE_JPEG;
        }
        return MediaType.parseMediaType(contentType);
    }

    private static final class NamedByteArrayResource extends ByteArrayResource {

        private final String filename;

        private NamedByteArrayResource(byte[] byteArray, String filename) {
            super(byteArray);
            this.filename = filename == null || filename.isBlank() ? "comprobante.jpg" : filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }
}
