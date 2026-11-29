using System.Net.Http.Json;
using System.Text.Json;
using ChozaMaui.Models;
using CommunityToolkit.Mvvm.ComponentModel;

namespace ChozaMaui.Services;

/// <summary>
/// Nombre, moneda y textos del negocio de esta instalacion. Se leen del servidor (GET /api/negocio, publico) y se
/// guardan en el telefono, asi los comprobantes y las pantallas siguen funcionando sin red.
/// </summary>
public sealed class NegocioService : ObservableObject
{
    private const string CacheKey = "negocio_cache";
    private static readonly JsonSerializerOptions Json = new(JsonSerializerDefaults.Web);

    private readonly IHttpClientFactory _httpClientFactory;
    private readonly SettingsService _settings;
    private NegocioResponse _actual;

    public NegocioService(IHttpClientFactory httpClientFactory, SettingsService settings)
    {
        _httpClientFactory = httpClientFactory;
        _settings = settings;
        _actual = LeerCache() ?? new NegocioResponse();
    }

    public string Nombre => string.IsNullOrWhiteSpace(_actual.Nombre) ? "Sistema POS" : _actual.Nombre.Trim();
    public string SimboloMoneda => string.IsNullOrWhiteSpace(_actual.SimboloMoneda) ? "$" : _actual.SimboloMoneda.Trim();
    public string PieComprobante => string.IsNullOrWhiteSpace(_actual.PieComprobante)
        ? "Gracias por su visita."
        : _actual.PieComprobante.Trim();
    public string? Ruc => string.IsNullOrWhiteSpace(_actual.Ruc) ? null : _actual.Ruc.Trim();
    public string? LeyendaRegimen => string.IsNullOrWhiteSpace(_actual.LeyendaRegimen) ? null : _actual.LeyendaRegimen.Trim();

    /// <summary>Lee los ajustes del servidor. Sin red o sin servidor configurado se queda con los guardados.</summary>
    public async Task RefrescarAsync()
    {
        if (!_settings.ServidorConfigurado || !_settings.TryGetBaseUri(out var baseUri, out _))
            return;

        try
        {
            using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(5));
            var client = _httpClientFactory.CreateClient("ChozaApi");
            client.BaseAddress = baseUri;

            var recibido = await client.GetFromJsonAsync<NegocioResponse>("/api/negocio", Json, cts.Token);
            if (recibido is null || string.IsNullOrWhiteSpace(recibido.Nombre))
                return;

            _actual = recibido;
            GuardarCache(recibido);
            OnPropertyChanged(string.Empty); // avisa que cambiaron todas las propiedades
        }
        catch
        {
            // sin conexion: se siguen usando los ajustes guardados
        }
    }

    private static NegocioResponse? LeerCache()
    {
        try
        {
            var texto = Preferences.Default.Get(CacheKey, string.Empty);
            return string.IsNullOrWhiteSpace(texto) ? null : JsonSerializer.Deserialize<NegocioResponse>(texto, Json);
        }
        catch
        {
            return null;
        }
    }

    private static void GuardarCache(NegocioResponse negocio)
    {
        try
        {
            Preferences.Default.Set(CacheKey, JsonSerializer.Serialize(negocio, Json));
        }
        catch
        {
            // la cache es opcional
        }
    }
}
