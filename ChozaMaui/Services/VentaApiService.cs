using System.Net.Http.Json;
using System.Text.Json;
using ChozaMaui.Models;

namespace ChozaMaui.Services;

/// <summary>
/// Venta directa de mostrador cobrada en caja (ingreso a la piscina, heladeria, etc.).
/// </summary>
public class VentaApiService
{
    private readonly IHttpClientFactory _httpClientFactory;
    private readonly SettingsService _settings;
    private static readonly JsonSerializerOptions _camelCase =
        new() { PropertyNamingPolicy = JsonNamingPolicy.CamelCase };

    public VentaApiService(IHttpClientFactory httpClientFactory, SettingsService settings)
    {
        _httpClientFactory = httpClientFactory;
        _settings = settings;
    }

    private HttpClient CreateClient()
    {
        if (!_settings.TryGetBaseUri(out var baseUri, out var errorMessage))
            throw new InvalidOperationException(errorMessage);

        var client = _httpClientFactory.CreateClient("ChozaApi");
        client.BaseAddress = baseUri;
        return client;
    }

    /// <summary>Productos de tipo servicio (sin inventario) activos: lo que se vende en el mostrador.</summary>
    public async Task<List<ProductoResponse>> GetTarifasAsync()
    {
        var client = CreateClient();
        var productos = await client.GetFromJsonAsync<List<ProductoResponse>>("/api/productos/activos") ?? [];
        return productos
            .Where(p => !p.ControlaStock && p.Estado)
            .OrderByDescending(p => p.Precio)
            .ToList();
    }

    /// <summary>Categorias (secciones del mostrador: Piscina, Heladeria...) para agrupar los productos.</summary>
    public async Task<List<CategoriaResponse>> GetCategoriasAsync()
    {
        var client = CreateClient();
        return await client.GetFromJsonAsync<List<CategoriaResponse>>("/api/categorias") ?? [];
    }

    public async Task<PedidoResponse> RegistrarVentaAsync(VentaDirectaRequest request)
    {
        var client = CreateClient();
        var response = await client.PostAsJsonAsync("/api/ventas/directa", request, _camelCase);

        if (!response.IsSuccessStatusCode)
            throw new InvalidOperationException(await LeerMensajeErrorAsync(response));

        return (await response.Content.ReadFromJsonAsync<PedidoResponse>())!;
    }

    // La API responde { codigo, mensaje, ... } en los errores de negocio.
    private static async Task<string> LeerMensajeErrorAsync(HttpResponseMessage response)
    {
        try
        {
            using var doc = JsonDocument.Parse(await response.Content.ReadAsStringAsync());
            if (doc.RootElement.TryGetProperty("mensaje", out var mensaje) && mensaje.GetString() is { Length: > 0 } texto)
                return texto;
        }
        catch { /* cuerpo no JSON */ }

        return response.StatusCode == System.Net.HttpStatusCode.Forbidden
            ? "Tu rol no puede registrar ventas."
            : $"No se pudo registrar la venta ({(int)response.StatusCode}).";
    }
}
