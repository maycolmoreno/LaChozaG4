using System.Net.Http.Json;
using System.Text.Json;
using ChozaMaui.Models;

namespace ChozaMaui.Services;

/// <summary>
/// Operaciones de API para Clientes.
/// </summary>
public class ClienteApiService
{
    private readonly HttpClient _http;
    private static readonly JsonSerializerOptions _camelCase =
        new() { PropertyNamingPolicy = JsonNamingPolicy.CamelCase };

    public ClienteApiService(HttpClient http) => _http = http;

    public async Task<List<ClienteResponse>> GetClientesAsync()
    {
        var r = await _http.GetAsync("/api/clientes");
        r.EnsureSuccessStatusCode();
        return (await r.Content.ReadFromJsonAsync<List<ClienteResponse>>()) ?? [];
    }

    /// <summary>Cedula estandar de "Consumidor final": cliente por defecto cuando no se identifica a nadie.</summary>
    public const string CedulaConsumidorFinal = "9999999999999";

    /// <summary>Devuelve el cliente "Consumidor final" y lo crea la primera vez.</summary>
    public async Task<ClienteResponse> ObtenerOCrearConsumidorFinalAsync()
    {
        var existente = (await GetClientesAsync()).FirstOrDefault(c => c.Cedula == CedulaConsumidorFinal);
        if (existente is not null)
            return existente;

        return await CrearClienteAsync(new ClienteRequest
        {
            Nombre = "Consumidor final",
            Cedula = CedulaConsumidorFinal,
            Estado = true
        });
    }

    public async Task<ClienteResponse> CrearClienteAsync(ClienteRequest req)
    {
        var r = await _http.PostAsJsonAsync("/api/clientes", req, _camelCase);
        r.EnsureSuccessStatusCode();
        return (await r.Content.ReadFromJsonAsync<ClienteResponse>())!;
    }

    public async Task<ClienteResponse> ActualizarClienteAsync(int id, ClienteRequest req)
    {
        var r = await _http.PutAsJsonAsync($"/api/clientes/{id}", req, _camelCase);
        r.EnsureSuccessStatusCode();
        return (await r.Content.ReadFromJsonAsync<ClienteResponse>())!;
    }

    public async Task EliminarClienteAsync(int id)
    {
        var r = await _http.DeleteAsync($"/api/clientes/{id}");
        r.EnsureSuccessStatusCode();
    }
}
