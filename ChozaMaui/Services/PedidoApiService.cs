using System.Net.Http.Json;
using System.Text.Json;
using ChozaMaui.Models;

namespace ChozaMaui.Services;

/// <summary>
/// Operaciones de API para Pedidos.
/// </summary>
public class PedidoApiService
{
    private readonly HttpClient _http;
    private static readonly JsonSerializerOptions _camelCase =
        new() { PropertyNamingPolicy = JsonNamingPolicy.CamelCase };

    public PedidoApiService(HttpClient http) => _http = http;

    public async Task<List<PedidoResponse>> GetPedidosAsync()
        => await _http.GetFromJsonAsync<List<PedidoResponse>>("/api/pedidos") ?? [];

    public async Task<PedidoResponse> GetPedidoPorIdAsync(int id)
        => (await _http.GetFromJsonAsync<PedidoResponse>($"/api/pedidos/{id}"))!;

    public async Task<PedidoResponse> GetPedidoRecientePorCuentaAsync(int idCuenta)
        => (await _http.GetFromJsonAsync<PedidoResponse>($"/api/pedidos/cuenta/{idCuenta}/reciente"))!;

    public async Task<PedidoResponse> CrearPedidoAsync(PedidoRequest request)
    {
        var response = await _http.PostAsJsonAsync("/api/pedidos", request, _camelCase);
        if (!response.IsSuccessStatusCode)
            throw new InvalidOperationException(await LeerMensajeErrorAsync(response));
        return (await response.Content.ReadFromJsonAsync<PedidoResponse>())!;
    }

    public async Task<PedidoResponse> CambiarEstadoPedidoAsync(int id, string nuevoEstado, string? motivo = null)
    {
        var estado = (nuevoEstado ?? string.Empty).Trim().ToUpperInvariant();

        // Cancelar exige el motivo (queda en el historial); el servidor valida quien puede hacerlo.
        if (estado == "CANCELADO")
        {
            var cancelacion = await _http.PatchAsJsonAsync($"/api/pedidos/{id}/cancelar", new { motivo }, _camelCase);
            if (!cancelacion.IsSuccessStatusCode)
                throw new InvalidOperationException(await LeerMensajeErrorAsync(cancelacion));
            return (await cancelacion.Content.ReadFromJsonAsync<PedidoResponse>())!;
        }

        var rutaSemantica = estado switch
        {
            "EN_COCINA" => $"/api/pedidos/{id}/confirmar",
            "LISTO" or "LISTO_PARA_ENTREGA" => $"/api/pedidos/{id}/listo",
            "COMPLETADO" or "ENTREGADO" => $"/api/pedidos/{id}/entregado",
            "CANCELADO" => $"/api/pedidos/{id}/cancelar",
            _ => null
        };

        HttpResponseMessage response;
        if (rutaSemantica is not null)
        {
            response = await _http.SendAsync(new HttpRequestMessage(HttpMethod.Patch, rutaSemantica));
        }
        else
        {
            response = await _http.PatchAsJsonAsync(
                $"/api/pedidos/{id}/estado",
                new CambiarEstadoRequest { Estado = estado },
                _camelCase);
        }

        if (!response.IsSuccessStatusCode)
            throw new InvalidOperationException(await LeerMensajeErrorAsync(response));
        return (await response.Content.ReadFromJsonAsync<PedidoResponse>())!;
    }

    /// <summary>Cocina o barra devuelven al camarero un pedido que no pueden preparar (motivo obligatorio).</summary>
    public async Task<PedidoResponse> DevolverPedidoAsync(int id, string motivo)
    {
        var response = await _http.PatchAsJsonAsync($"/api/pedidos/{id}/devolver", new { motivo }, _camelCase);
        if (!response.IsSuccessStatusCode)
            throw new InvalidOperationException(await LeerMensajeErrorAsync(response));
        return (await response.Content.ReadFromJsonAsync<PedidoResponse>())!;
    }

    // La API responde { codigo, mensaje, ... } en los errores de negocio.
    private static async Task<string> LeerMensajeErrorAsync(HttpResponseMessage response)
    {
        try
        {
            using var doc = System.Text.Json.JsonDocument.Parse(await response.Content.ReadAsStringAsync());
            if (doc.RootElement.TryGetProperty("mensaje", out var mensaje) && mensaje.GetString() is { Length: > 0 } texto)
                return texto;
        }
        catch { /* cuerpo no JSON */ }

        return response.StatusCode == System.Net.HttpStatusCode.Forbidden
            ? "No tienes permiso para realizar esta accion."
            : $"No se pudo completar la operacion ({(int)response.StatusCode}).";
    }
}
