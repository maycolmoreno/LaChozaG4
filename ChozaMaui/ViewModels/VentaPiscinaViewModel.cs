using System.Collections.ObjectModel;
using ChozaMaui.Models;
using ChozaMaui.Services;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;

namespace ChozaMaui.ViewModels;

/// <summary>Un producto del mostrador con su contador de unidades.</summary>
public partial class TarifaItemViewModel : ObservableObject
{
    private readonly Action _cambio;

    public TarifaItemViewModel(ProductoResponse producto, Action cambio)
    {
        Producto = producto;
        _cambio = cambio;
    }

    public ProductoResponse Producto { get; }
    public string Nombre => Producto.Nombre;
    public string PrecioTexto => $"${Producto.Precio:0.00} c/u";

    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(Subtotal))]
    [NotifyPropertyChangedFor(nameof(SubtotalTexto))]
    private int cantidad;

    public double Subtotal => Cantidad * Producto.Precio;
    public string SubtotalTexto => $"${Subtotal:0.00}";

    partial void OnCantidadChanged(int value) => _cambio();

    [RelayCommand] private void Sumar() => Cantidad++;
    [RelayCommand] private void Restar() { if (Cantidad > 0) Cantidad--; }
}

/// <summary>Una seccion del mostrador (categoria): Piscina, Heladeria...</summary>
public partial class SeccionViewModel : ObservableObject
{
    public SeccionViewModel(int idcategoria, string nombre)
    {
        Idcategoria = idcategoria;
        Nombre = nombre;
    }

    public int Idcategoria { get; }
    public string Nombre { get; }

    [ObservableProperty] private bool seleccionada;
}

/// <summary>Venta de mostrador: servicios sin inventario cobrados en caja, agrupados por seccion.</summary>
public partial class VentaPiscinaViewModel : ObservableObject
{
    private readonly VentaApiService _api;
    private readonly CajaApiService _cajaApi;
    private readonly ReceiptPdfService _receipt;
    private readonly SessionService _session;
    private DateTimeOffset? _ultimaCargaUtc;
    private static readonly TimeSpan VentanaMinimaRecarga = TimeSpan.FromSeconds(10);

    public VentaPiscinaViewModel(VentaApiService api, CajaApiService cajaApi,
        ReceiptPdfService receipt, SessionService session)
    {
        _api = api;
        _cajaApi = cajaApi;
        _receipt = receipt;
        _session = session;
    }

    /// <summary>Todos los productos (los totales cuentan lo elegido en cualquier seccion).</summary>
    public ObservableCollection<TarifaItemViewModel> Tarifas { get; } = [];

    /// <summary>Los de la seccion elegida.</summary>
    public ObservableCollection<TarifaItemViewModel> TarifasVisibles { get; } = [];

    public ObservableCollection<SeccionViewModel> Secciones { get; } = [];

    /// <summary>Con una sola seccion no hace falta mostrar el selector.</summary>
    public bool HaySecciones => Secciones.Count > 1;

    private int? _seccionActual;

    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(PuedeCobrar))]
    private bool isBusy;

    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(PuedeCobrar))]
    [NotifyPropertyChangedFor(nameof(MostrarAvisoCaja))]
    private bool cajaAbierta;

    [ObservableProperty] private string mensaje = string.Empty;
    [ObservableProperty] private bool mensajeEsError;

    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(EsEfectivo))]
    [NotifyPropertyChangedFor(nameof(EsTarjeta))]
    [NotifyPropertyChangedFor(nameof(EsTransferencia))]
    private string metodoPago = "EFECTIVO";

    // Efectivo: monto recibido para calcular el cambio
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(CambioTexto))]
    [NotifyPropertyChangedFor(nameof(HayCambio))]
    private string montoRecibido = string.Empty;

    public string NombreUsuario => _session.NombreCompleto ?? _session.Username ?? "Cajero";

    public int TotalArticulos => Tarifas.Sum(t => t.Cantidad);
    public double Total => Tarifas.Sum(t => t.Subtotal);
    public string TotalTexto => $"${Total:0.00}";
    public string ResumenTexto => TotalArticulos == 0
        ? "Selecciona los productos"
        : $"{TotalArticulos} {(TotalArticulos == 1 ? "artículo" : "artículos")}";

    public bool EsEfectivo => MetodoPago == "EFECTIVO";
    public bool EsTarjeta => MetodoPago == "TARJETA";
    public bool EsTransferencia => MetodoPago == "TRANSFERENCIA";

    public bool MostrarAvisoCaja => !CajaAbierta;
    public bool PuedeCobrar => CajaAbierta && !IsBusy && Total > 0;

    public bool HayCambio => EsEfectivo && Cambio > 0;
    private double Cambio =>
        double.TryParse(MontoRecibido, System.Globalization.NumberStyles.Any,
            System.Globalization.CultureInfo.InvariantCulture, out var recibido) && recibido > Total
            ? Math.Round(recibido - Total, 2)
            : 0;
    public string CambioTexto => $"Cambio: ${Cambio:0.00}";

    public Task CargarSiEsNecesarioAsync()
        => CargarInternoAsync(force: false);

    [RelayCommand]
    public Task CargarAsync() => CargarInternoAsync(force: true);

    private async Task CargarInternoAsync(bool force)
    {
        if (IsBusy) return;
        if (!force && _ultimaCargaUtc is not null && Tarifas.Count > 0
            && DateTimeOffset.UtcNow - _ultimaCargaUtc < VentanaMinimaRecarga)
            return;

        IsBusy = true;
        try
        {
            CajaAbierta = (await _cajaApi.ObtenerCajaAbiertaAsync())?.Estado == "ABIERTA";

            // Conserva las cantidades ya elegidas al refrescar
            var previas = Tarifas.ToDictionary(t => t.Producto.Idproducto, t => t.Cantidad);
            var tarifas = await _api.GetTarifasAsync();

            Tarifas.Clear();
            foreach (var p in tarifas)
            {
                var item = new TarifaItemViewModel(p, NotificarTotales);
                if (previas.TryGetValue(p.Idproducto, out var cant)) item.Cantidad = cant;
                Tarifas.Add(item);
            }

            await ArmarSeccionesAsync();
            NotificarTotales();

            if (Tarifas.Count == 0)
                Informar("No hay productos de mostrador. Crea productos sin control de inventario en una categoría (Piscina, Heladería…).", true);
            else
                Mensaje = string.Empty;

            _ultimaCargaUtc = DateTimeOffset.UtcNow;
        }
        catch (Exception ex)
        {
            Informar($"Error al cargar: {ex.Message}", true);
        }
        finally
        {
            IsBusy = false;
        }
    }

    /// <summary>Una seccion por categoria que tenga productos; conserva la elegida al refrescar.</summary>
    private async Task ArmarSeccionesAsync()
    {
        var nombres = new Dictionary<int, string>();
        try
        {
            foreach (var c in await _api.GetCategoriasAsync()) nombres[c.Idcategoria] = c.Nombre;
        }
        catch
        {
            // sin nombres de categoria se muestran todos los productos juntos
        }

        Secciones.Clear();
        foreach (var grupo in Tarifas.GroupBy(t => t.Producto.CategoriaId)
                     .OrderBy(g => nombres.GetValueOrDefault(g.Key, string.Empty), StringComparer.CurrentCultureIgnoreCase))
        {
            Secciones.Add(new SeccionViewModel(grupo.Key, nombres.GetValueOrDefault(grupo.Key, "Otros")));
        }

        if (_seccionActual is null || Secciones.All(s => s.Idcategoria != _seccionActual))
            _seccionActual = Secciones.FirstOrDefault()?.Idcategoria;

        AplicarSeccion();
        OnPropertyChanged(nameof(HaySecciones));
    }

    private void AplicarSeccion()
    {
        foreach (var s in Secciones) s.Seleccionada = s.Idcategoria == _seccionActual;

        TarifasVisibles.Clear();
        foreach (var t in Tarifas.Where(t => _seccionActual is null || t.Producto.CategoriaId == _seccionActual))
            TarifasVisibles.Add(t);
    }

    [RelayCommand]
    private void SeleccionarSeccion(SeccionViewModel seccion)
    {
        _seccionActual = seccion.Idcategoria;
        AplicarSeccion();
    }

    [RelayCommand]
    private void SeleccionarMetodo(string metodo)
    {
        MetodoPago = metodo;
        if (!EsEfectivo) MontoRecibido = string.Empty;
    }

    [RelayCommand]
    private void Limpiar()
    {
        foreach (var t in Tarifas) t.Cantidad = 0;
        MontoRecibido = string.Empty;
        Mensaje = string.Empty;
    }

    [RelayCommand]
    private async Task CobrarAsync()
    {
        if (!PuedeCobrar) return;

        if (EsEfectivo && !string.IsNullOrWhiteSpace(MontoRecibido)
            && (!double.TryParse(MontoRecibido, System.Globalization.NumberStyles.Any,
                    System.Globalization.CultureInfo.InvariantCulture, out var recibido) || recibido < Total))
        {
            Informar("El monto recibido no cubre el total.", true);
            return;
        }

        var items = Tarifas.Where(t => t.Cantidad > 0)
            .Select(t => new VentaDirectaItem { IdProducto = t.Producto.Idproducto, Cantidad = t.Cantidad })
            .ToList();

        IsBusy = true;
        Mensaje = string.Empty;
        PedidoResponse pedido;
        try
        {
            pedido = await _api.RegistrarVentaAsync(new VentaDirectaRequest { Metodo = MetodoPago, Items = items });
        }
        catch (Exception ex)
        {
            Informar(ex.Message, true);
            IsBusy = false;
            return;
        }

        // La venta ya quedó cobrada: limpiar primero para no duplicar si falla el ticket.
        var totalCobrado = Total;
        Limpiar();
        Informar($"Venta registrada: ${totalCobrado:0.00}", false);
        IsBusy = false;

        try
        {
            var ruta = await _receipt.GenerarReciboPedidoAsync(pedido, _session.NombreCompleto ?? _session.Username ?? "");
            await Share.Default.RequestAsync(new ShareFileRequest
            {
                Title = $"Ticket de venta #{pedido.Idpedido}",
                File = new ShareFile(ruta, "application/pdf")
            });
        }
        catch (Exception ex)
        {
            Informar($"Venta registrada (${totalCobrado:0.00}), pero no se pudo generar el ticket: {ex.Message}", true);
        }
    }

    private void NotificarTotales()
    {
        OnPropertyChanged(nameof(TotalArticulos));
        OnPropertyChanged(nameof(Total));
        OnPropertyChanged(nameof(TotalTexto));
        OnPropertyChanged(nameof(ResumenTexto));
        OnPropertyChanged(nameof(PuedeCobrar));
        OnPropertyChanged(nameof(CambioTexto));
        OnPropertyChanged(nameof(HayCambio));
    }

    private void Informar(string texto, bool error)
    {
        Mensaje = texto;
        MensajeEsError = error;
    }
}
