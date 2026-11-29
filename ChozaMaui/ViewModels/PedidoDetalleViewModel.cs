using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using ChozaMaui.Models;
using ChozaMaui.Services;

namespace ChozaMaui.ViewModels;

[QueryProperty(nameof(PedidoId), "id")]
public partial class PedidoDetalleViewModel : ObservableObject
{
    private readonly PedidoPresentationService _presentation;
    private readonly PosOrderWorkflowService _pedidoWorkflow;
    private readonly SessionService _session;

    [ObservableProperty] private int pedidoId;
    [ObservableProperty] private bool isBusy;
    [ObservableProperty] private string errorMessage = string.Empty;

    // Datos del pedido
    [ObservableProperty] private string tituloPedido = string.Empty;
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(PuedeEnviarCocina))]
    [NotifyPropertyChangedFor(nameof(PuedeMarcarListo))]
    [NotifyPropertyChangedFor(nameof(PuedeEntregarCliente))]
    [NotifyPropertyChangedFor(nameof(PuedeCancelarPedido))]
    private string estado = string.Empty;
    [ObservableProperty] private string estadoColor = "#6b7280";
    [ObservableProperty] private string estadoBadgeTexto = string.Empty;
    [ObservableProperty] private string fechaTexto = string.Empty;
    [ObservableProperty] private string subtituloPedido = string.Empty;
    [ObservableProperty] private string mesaTexto = string.Empty;
    [ObservableProperty] private string mesaCapacidadTexto = "-";
    [ObservableProperty] private string clienteTexto = string.Empty;
    [ObservableProperty] private string clienteTelefonoTexto = "-";
    [ObservableProperty] private string meseroTexto = "Sin asignar";
    [ObservableProperty] private string meseroHoraTexto = "-";
    [ObservableProperty] private string observaciones = string.Empty;
    [ObservableProperty] private double total;
    [ObservableProperty] private double subtotal;
    [ObservableProperty] private double impuestos;
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(PuedeMarcarListo))]
    [NotifyPropertyChangedFor(nameof(PuedeCancelarPedido))]
    private PedidoResponse? pedidoCompleto;

    [ObservableProperty] private string mensajeCambio = string.Empty;

    public ObservableCollection<PedidoDetalleResponse> Detalles { get; } = [];
    public ObservableCollection<PedidoTimelineItem> Historial { get; } = [];

    public bool PuedeIrAPagar =>
        !string.Equals(_session.Rol, "CAMARERO", StringComparison.OrdinalIgnoreCase);

    public PedidoDetalleViewModel(PedidoPresentationService presentation, PosOrderWorkflowService pedidoWorkflow, SessionService session)
    {
        _presentation = presentation;
        _pedidoWorkflow = pedidoWorkflow;
        _session = session;
    }

    partial void OnPedidoIdChanged(int value)
    {
        if (value > 0)
            MainThread.BeginInvokeOnMainThread(async () => await CargarAsync());
    }

    partial void OnEstadoChanged(string value)
    {
        EstadoBadgeTexto = _presentation.MapearEstadoVisual(value);
    }

    [RelayCommand]
    public async Task CargarAsync()
    {
        if (PedidoId <= 0) return;
        IsBusy = true;
        ErrorMessage = string.Empty;
        try
        {
            var p = await _pedidoWorkflow.ObtenerPedidoDetalleAsync(PedidoId);
            PedidoCompleto = p;
            AplicarPresentacion(_presentation.BuildDetail(p));

            Detalles.Clear();
            foreach (var d in p.Detalle ?? [])
                Detalles.Add(d);

        }
        catch (Exception ex)
        {
            ErrorMessage = $"Error cargando detalle: {ex.Message}";
        }
        finally
        {
            IsBusy = false;
        }
    }

    [RelayCommand]
    public Task CambiarEstadoRapidoAsync(string nuevoEstado)
        => CambiarEstadoConMotivoAsync(nuevoEstado, null);

    // Un [RelayCommand] admite un solo parametro: la version con motivo (cancelar) es un metodo aparte.
    private async Task CambiarEstadoConMotivoAsync(string nuevoEstado, string? motivo)
    {
        if (string.IsNullOrWhiteSpace(nuevoEstado) || nuevoEstado == Estado)
            return;

        if (nuevoEstado == "EN_COCINA" && !PuedeEnviarCocina)
        {
            MensajeCambio = "Tu perfil no tiene autorizacion para enviar pedidos a cocina.";
            return;
        }

        if (nuevoEstado == "LISTO_PARA_ENTREGA" && !PuedeMarcarListo)
        {
            MensajeCambio = "Solo cocina o admin pueden despachar pedidos de cocina.";
            return;
        }

        IsBusy = true;
        MensajeCambio = string.Empty;
        try
        {
            var actualizado = await _pedidoWorkflow.CambiarEstadoPedidoAsync(PedidoId, nuevoEstado, motivo);
            PedidoCompleto = actualizado;
            AplicarPresentacion(_presentation.BuildDetail(actualizado));
            MensajeCambio = $"Estado actualizado: {EstadoBadgeTexto}";
        }
        catch (Exception ex)
        {
            MensajeCambio = $"Error: {ex.Message}";
        }
        finally
        {
            IsBusy = false;
        }
    }

    [RelayCommand]
    public async Task CancelarPedidoAsync()
    {
        var motivo = await Shell.Current.DisplayPromptAsync(
            "Cancelar pedido", "¿Por qué se cancela el pedido?", "Cancelar pedido", "Volver",
            "Motivo", maxLength: 200);
        if (motivo is null)
            return; // eligio Volver
        if (string.IsNullOrWhiteSpace(motivo))
        {
            MensajeCambio = "Indica el motivo para cancelar el pedido.";
            return;
        }
        await CambiarEstadoConMotivoAsync("CANCELADO", motivo.Trim());
    }

    // Cocina o barra devuelven el pedido al camarero (ej. se acabo un ingrediente): vuelve a PENDIENTE.
    [RelayCommand]
    public async Task DevolverPedidoAsync()
    {
        if (!PuedeMarcarListo)
            return;

        var motivo = await Shell.Current.DisplayPromptAsync(
            "Devolver pedido", "¿Por qué no se puede preparar?", "Devolver al camarero", "Volver",
            "Motivo (ej. se acabo el pollo)", maxLength: 200);
        if (motivo is null)
            return; // eligio Volver
        if (string.IsNullOrWhiteSpace(motivo))
        {
            MensajeCambio = "Indica el motivo para devolver el pedido.";
            return;
        }

        IsBusy = true;
        MensajeCambio = string.Empty;
        try
        {
            var actualizado = await _pedidoWorkflow.DevolverPedidoAsync(PedidoId, motivo.Trim());
            PedidoCompleto = actualizado;
            AplicarPresentacion(_presentation.BuildDetail(actualizado));
            MensajeCambio = "Pedido devuelto al camarero.";
        }
        catch (Exception ex)
        {
            MensajeCambio = $"Error: {ex.Message}";
        }
        finally
        {
            IsBusy = false;
        }
    }

    [RelayCommand]
    public async Task VolverAsync()
    {
        await Shell.Current.GoToAsync("..");
    }

    [RelayCommand]
    public async Task IrAPagarAsync()
    {
        if (PedidoCompleto is null) return;
        await Shell.Current.GoToAsync("pago",
            new Dictionary<string, object> { { "Pedido", PedidoCompleto } });
    }

    public bool PuedeEnviarCocina =>
        Estado == "PENDIENTE" &&
        !string.Equals(_session.Rol, "COCINA", StringComparison.OrdinalIgnoreCase) &&
        !string.Equals(_session.Rol, "BAR", StringComparison.OrdinalIgnoreCase);
    // Cocina y barra terminan cada una su parte; el pedido queda listo cuando ambas terminan.
    public bool PuedeMarcarListo =>
        PedidoCompleto is not null
            ? PedidoCompleto.PendienteParaRol(_session.Rol)
            : (Estado is "EN_COCINA" or "EN_BAR" or "EN_PROCESO") &&
              (_session.Rol?.Equals("ADMIN", StringComparison.OrdinalIgnoreCase) == true ||
               _session.Rol?.Equals("COCINA", StringComparison.OrdinalIgnoreCase) == true ||
               _session.Rol?.Equals("BAR", StringComparison.OrdinalIgnoreCase) == true);
    public bool PuedeEntregarCliente => Estado is "LISTO" or "LISTO_PARA_ENTREGA";
    // ADMIN cancela cualquier pedido activo; el camarero, solo los suyos y mientras estan PENDIENTES.
    public bool PuedeCancelarPedido =>
        Estado is not ("COMPLETADO" or "ENTREGADO" or "CANCELADO") &&
        (string.Equals(_session.Rol, "ADMIN", StringComparison.OrdinalIgnoreCase) ||
         (string.Equals(_session.Rol, "CAMARERO", StringComparison.OrdinalIgnoreCase) &&
          Estado == "PENDIENTE" &&
          string.Equals(PedidoCompleto?.Usuario?.Username, _session.Username, StringComparison.OrdinalIgnoreCase)));

    private void AplicarPresentacion(PedidoDetailPresentationModel model)
    {
        TituloPedido = model.TituloPedido;
        SubtituloPedido = model.SubtituloPedido;
        Estado = model.Estado;
        EstadoColor = model.EstadoColor;
        EstadoBadgeTexto = model.EstadoBadgeTexto;
        FechaTexto = model.FechaTexto;
        MesaTexto = model.MesaTexto;
        MesaCapacidadTexto = model.MesaCapacidadTexto;
        ClienteTexto = model.ClienteTexto;
        ClienteTelefonoTexto = model.ClienteTelefonoTexto;
        MeseroTexto = model.MeseroTexto;
        MeseroHoraTexto = model.MeseroHoraTexto;
        Observaciones = model.Observaciones;
        Total = model.Total;
        Subtotal = model.Subtotal;
        Impuestos = model.Impuestos;

        Historial.Clear();
        foreach (var item in model.Historial)
            Historial.Add(item);
    }

}

public class PedidoTimelineItem
{
    public string Hora { get; set; } = "--:-- --";
    public string Evento { get; set; } = string.Empty;
    public string Responsable { get; set; } = string.Empty;
    public string DotColor { get; set; } = "#d1d5db";
    public bool MostrarLinea { get; set; }
}
