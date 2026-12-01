using System.Net;
using System.Net.Http.Headers;

namespace ChozaMaui.Services;

/// <summary>
/// DelegatingHandler que inyecta el JWT en cada request automáticamente.
/// Elimina la necesidad de adjuntar manualmente el token en cada servicio HTTP.
/// Si el servidor responde 401 a una peticion con sesion, la sesion se da por vencida y se vuelve al login.
/// </summary>
public class AuthHandler : DelegatingHandler
{
    private readonly SessionService _session;

    public AuthHandler(SessionService session) => _session = session;

    protected override async Task<HttpResponseMessage> SendAsync(
        HttpRequestMessage request, CancellationToken cancellationToken)
    {
        var teniaSesion = _session.Token is not null;
        if (teniaSesion)
            request.Headers.Authorization =
                new AuthenticationHeaderValue("Bearer", _session.Token);

        var respuesta = await base.SendAsync(request, cancellationToken);

        if (EsSesionVencida(respuesta.StatusCode, teniaSesion, request.RequestUri?.AbsolutePath))
            _session.MarcarSesionExpirada();

        return respuesta;
    }

    /// <summary>
    /// 401 con sesion abierta = el token ya no sirve. El login queda fuera: ahi un 401 es "usuario o clave incorrectos".
    /// </summary>
    public static bool EsSesionVencida(HttpStatusCode codigo, bool teniaSesion, string? ruta)
        => codigo == HttpStatusCode.Unauthorized
           && teniaSesion
           && !(ruta ?? string.Empty).EndsWith("/api/usuarios/login", StringComparison.OrdinalIgnoreCase);
}
