namespace ChozaMaui.Services;

/// <summary>
/// Pone en cada peticion el servidor (esquema, host y puerto) que haya en ajustes EN ESE MOMENTO.
/// Los servicios de API guardan la direccion al crearse; los que son unicos (singleton) se crean al arrancar con la
/// direccion por defecto y, si despues se cambia el servidor en el login, seguian usando la vieja
/// (error "connection refused" a 192.168.0.1). Con este manejador la direccion siempre es la vigente.
/// </summary>
public class ServerAddressHandler : DelegatingHandler
{
    private readonly SettingsService _settings;

    public ServerAddressHandler(SettingsService settings) => _settings = settings;

    protected override Task<HttpResponseMessage> SendAsync(
        HttpRequestMessage request, CancellationToken cancellationToken)
    {
        if (!_settings.ServidorConfigurado)
            throw new InvalidOperationException(SettingsService.AvisoSinServidor);

        if (request.RequestUri is { IsAbsoluteUri: true } actual
            && _settings.TryGetBaseUri(out var servidor, out _))
        {
            request.RequestUri = Reescribir(actual, servidor);
        }

        return base.SendAsync(request, cancellationToken);
    }

    /// <summary>Cambia esquema, host y puerto de <paramref name="original"/> por los del servidor, conservando ruta y consulta.</summary>
    public static Uri Reescribir(Uri original, Uri servidor)
        => new UriBuilder(original)
        {
            Scheme = servidor.Scheme,
            Host = servidor.Host,
            Port = servidor.Port
        }.Uri;
}
