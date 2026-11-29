package com.choza.consumochoza.service.impl;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.choza.consumochoza.modelo.dto.PedidoDTO;
import com.choza.consumochoza.modelo.dto.PedidosPaginadosDTO;
import com.choza.consumochoza.service.IPedidoService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PedidoServiceImpl implements IPedidoService {

    private final WebClient webClient;
    private static final String ENDPOINT = "/pedidos";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @Override
    public List<PedidoDTO> listarTodos() {
        try {
            return webClient.get()
                    .uri(ENDPOINT)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<List<PedidoDTO>>() {})
                    .block(TIMEOUT);
        } catch (Exception e) {
            log.error("Error al listar pedidos: {}", e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo cargar la lista de pedidos.", e);
        }
    }

    /**
     * Paginación y filtrado en SERVIDOR — llama al endpoint /api/pedidos/paginado
     * del backend pisip en lugar de descargar todo y filtrar en memoria.
     */
    @Override
    public PedidosPaginadosDTO listarConFiltros(String estado, String busqueda,
                                                 LocalDate fechaDesde, LocalDate fechaHasta,
                                                 int page, int size) {
        try {
            return webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ENDPOINT + "/paginado")
                            .queryParamIfPresent("estado",
                                    Optional.ofNullable(estado).filter(s -> !s.isBlank() && !"TODOS".equalsIgnoreCase(s)))
                            .queryParamIfPresent("q",
                                    Optional.ofNullable(busqueda).filter(s -> !s.isBlank()))
                            .queryParamIfPresent("fechaDesde",
                                    Optional.ofNullable(fechaDesde))
                            .queryParamIfPresent("fechaHasta",
                                    Optional.ofNullable(fechaHasta))
                            .queryParam("page", page)
                            .queryParam("size", size)
                            .build())
                    .retrieve()
                    .bodyToMono(PedidosPaginadosDTO.class)
                    .block(TIMEOUT);
        } catch (Exception e) {
            log.error("Error al listar pedidos paginados: {}", e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo cargar la lista de pedidos.", e);
        }
    }

    @Override
    public PedidoDTO obtenerPorId(int id) {
        return webClient.get()
                .uri(ENDPOINT + "/{id}", id)
                .retrieve()
                .bodyToMono(PedidoDTO.class)
                .block(TIMEOUT);
    }

    @Override
    public PedidoDTO crear(PedidoDTO pedido) {
        return webClient.post()
                .uri(ENDPOINT)
                .bodyValue(pedido)
                .retrieve()
                .bodyToMono(PedidoDTO.class)
                .block(TIMEOUT);
    }

    @Override
    public PedidoDTO actualizar(int id, PedidoDTO pedido) {
        return webClient.put()
                .uri(ENDPOINT + "/{id}", id)
                .bodyValue(pedido)
                .retrieve()
                .bodyToMono(PedidoDTO.class)
                .block(TIMEOUT);
    }

    @Override
    public PedidoDTO cambiarEstado(int id, String estado) {
        return webClient.patch()
                .uri(ENDPOINT + "/{id}/estado", id)
                .bodyValue(java.util.Map.of("estado", estado))
                .retrieve()
                .bodyToMono(PedidoDTO.class)
                .block(TIMEOUT);
    }

    @Override
    public List<PedidoDTO> listarProduccion(String destino) {
        try {
            return webClient.get()
                    .uri(ENDPOINT + "/produccion/{destino}", destino)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<List<PedidoDTO>>() {})
                    .block(TIMEOUT);
        } catch (Exception e) {
            log.error("Error al listar produccion {}: {}", destino, e.getMessage());
            throw ApiErrorUtil.toApiException("No se pudo cargar la lista de produccion.", e);
        }
    }

    @Override
    public PedidoDTO marcarListo(int id, String destino) {
        return webClient.patch()
                .uri(ENDPOINT + "/{id}/listo?destino={destino}", id, destino)
                .retrieve()
                .bodyToMono(PedidoDTO.class)
                .block(TIMEOUT);
    }

    @Override
    public PedidoDTO cancelar(int id, String motivo) {
        return webClient.patch()
                .uri(ENDPOINT + "/{id}/cancelar", id)
                .bodyValue(java.util.Map.of("motivo", motivo))
                .retrieve()
                .bodyToMono(PedidoDTO.class)
                .block(TIMEOUT);
    }

    @Override
    public void eliminar(int id) {
        webClient.delete()
                .uri(ENDPOINT + "/{id}", id)
                .retrieve()
                .toBodilessEntity()
                .block(TIMEOUT);
    }
}
