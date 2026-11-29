using System.Collections.ObjectModel;
using System.Globalization;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using ChozaMaui.Models;
using ChozaMaui.Services;

namespace ChozaMaui.ViewModels;

[QueryProperty(nameof(Pedido), "Pedido")]
public partial class PagoViewModel : ObservableObject
{
    private readonly SessionService _session;
    private readonly PagoComprobanteService _comprobantes;
    private readonly PagoValidationService _validation;
    private readonly PagoWorkflowService _workflow;
    private readonly SemaphoreSlim _refreshLock = new(1, 1);
    private DateTimeOffset? _ultimaCargaUtc;
    private int? _pedidoCargadoId;
    private static readonly TimeSpan VentanaMinimaRecarga = TimeSpan.FromSeconds(10);

    // ── Datos del pedido recibido ─────────────────────────────────
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(Consumo))]
    [NotifyPropertyChangedFor(nameof(TotalPedido))]
    [NotifyPropertyChangedFor(nameof(ClienteNombreTexto))]
    [NotifyPropertyChangedFor(nameof(CantidadProductosTexto))]
    [NotifyPropertyChangedFor(nameof(SubtituloPantalla))]
    [NotifyPropertyChangedFor(nameof(HoraAperturaTexto))]
    private PedidoResponse? pedido;

    // ── Estado de la cuenta ───────────────────────────────────────
    [NotifyPropertyChangedFor(nameof(PuedeSubirComprobante))]
    [NotifyCanExecuteChangedFor(nameof(SubirComprobanteCommand))]
    [NotifyPropertyChangedFor(nameof(SubtituloPantalla))]
    [NotifyPropertyChangedFor(nameof(HoraAperturaTexto))]
    [ObservableProperty] private CuentaResponse? cuenta;
    [ObservableProperty] private bool tieneCuenta;

    // ── Formulario de pago ────────────────────────────────────────
    [ObservableProperty] private string montoStr = string.Empty;
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(EsMetodoEfectivo))]
    [NotifyPropertyChangedFor(nameof(EsMetodoTarjeta))]
    [NotifyPropertyChangedFor(nameof(EsMetodoTransferencia))]
    [NotifyPropertyChangedFor(nameof(EsMetodoOtro))]
    private string metodoSeleccionado = "EFECTIVO";
    [ObservableProperty] private string referencia = string.Empty;

    // ── Dividir la cuenta y propina ───────────────────────────────
    /// <summary>MONTO = todo el saldo o una parte igual; ITEMS = cada quien paga las unidades que consumio.</summary>
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(EsModoMonto))]
    [NotifyPropertyChangedFor(nameof(EsModoItems))]
    private string modoCobro = "MONTO";

    /// <summary>Partes iguales en que se divide la cuenta (0 = sin dividir).</summary>
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(TextoParte))]
    [NotifyPropertyChangedFor(nameof(EstaDividida))]
    private int partesTotal;

    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(TextoParte))]
    private int parteActual = 1;

    /// <summary>Porcentaje de propina elegido; null = valor escrito a mano.</summary>
    [ObservableProperty] private int? pctPropina;
    [ObservableProperty] private string propinaStr = string.Empty;
    private bool _ajustandoPropina;

    /// <summary>Unidades por pagar de cada linea de la cuenta (modo ITEMS).</summary>
    public ObservableCollection<ItemPorPagar> ItemsPorPagar { get; } = [];

    // ── Monto recibido y cambio (efectivo) ────────────────────────
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(Cambio))]
    [NotifyPropertyChangedFor(nameof(HayCambio))]
    [NotifyPropertyChangedFor(nameof(FaltaPorRecibir))]
    [NotifyPropertyChangedFor(nameof(TieneFaltanteEfectivo))]
    [NotifyPropertyChangedFor(nameof(PuedeCobrar))]
    private double montoRecibido;

    // ── Resultado pago ────────────────────────────────────────────
    [ObservableProperty] private PagoResponse? ultimoPago;
    [ObservableProperty] private bool pagoRegistrado;
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(PuedeCobrar))]
    private bool isBusy;
    [ObservableProperty] private string mensaje = string.Empty;
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(TotalCobro))]
    [NotifyPropertyChangedFor(nameof(Cambio))]
    [NotifyPropertyChangedFor(nameof(HayCambio))]
    [NotifyPropertyChangedFor(nameof(FaltaPorRecibir))]
    [NotifyPropertyChangedFor(nameof(TieneFaltanteEfectivo))]
    [NotifyPropertyChangedFor(nameof(Saldo))]
    [NotifyPropertyChangedFor(nameof(PuedeCobrar))]
    [NotifyPropertyChangedFor(nameof(NotaMinimoEfectivo))]
    private double saldoPendienteActual;

    // ── Comprobante: captura ──────────────────────────────────────
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(TieneComprobante))]
    [NotifyCanExecuteChangedFor(nameof(SubirComprobanteCommand))]
    private string? rutaArchivoComprobante;
    [ObservableProperty] private ImageSource? imagenComprobante;

    // ── Comprobante: estados de subida ────────────────────────────
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(PuedeSubirComprobante))]
    [NotifyPropertyChangedFor(nameof(PuedeCobrar))]
    [NotifyCanExecuteChangedFor(nameof(SubirComprobanteCommand))]
    private bool subiendoComprobante;

    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(PuedeSubirComprobante))]
    [NotifyPropertyChangedFor(nameof(PuedeCobrar))]
    [NotifyCanExecuteChangedFor(nameof(SubirComprobanteCommand))]
    private bool comprobanteSubido;

    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(HayErrorComprobante))]
    private string errorComprobante = string.Empty;
    [ObservableProperty] private int    intentosSubida;
    [ObservableProperty] private ComprobanteResponse? ultimoComprobante;

    // ── Propiedades derivadas ─────────────────────────────────────
    public bool TieneComprobante       => !string.IsNullOrEmpty(RutaArchivoComprobante);
    public bool PuedeSubirComprobante  => TieneComprobante
                                          && Cuenta is not null
                                          && UltimoPago is not null
                                          && !SubiendoComprobante
                                          && !ComprobanteSubido;
    public bool HayErrorComprobante    => !string.IsNullOrEmpty(ErrorComprobante);

    public List<string> MetodosPago { get; } = ["EFECTIVO", "TARJETA", "TRANSFERENCIA", "OTRO"];
    public bool EsMetodoEfectivo      => MetodoSeleccionado == "EFECTIVO";
    public bool EsMetodoTarjeta       => MetodoSeleccionado == "TARJETA";
    public bool EsMetodoTransferencia => MetodoSeleccionado == "TRANSFERENCIA";
    public bool EsMetodoOtro          => MetodoSeleccionado == "OTRO";
    public bool TieneMontoRecibido    => EsMetodoEfectivo;

    public double Consumo     => Pedido?.Subtotal ?? 0;
    public double TotalPedido => Pedido?.Total ?? 0;
    /// <summary>Saldo de la cuenta que falta por cobrar.</summary>
    public double TotalCobro  => SaldoPendienteActual > 0 ? SaldoPendienteActual : TotalPedido;

    public bool EsModoMonto => ModoCobro == "MONTO";
    public bool EsModoItems => ModoCobro == "ITEMS";
    public bool EstaDividida => PartesTotal > 1;
    public string TextoParte => PartesTotal > 1
        ? $"Parte {ParteActual} de {PartesTotal}" + (ParteActual < PartesTotal ? $" · quedan {PartesTotal - ParteActual}" : " · la última")
        : string.Empty;

    /// <summary>Lo que se cobra ahora: todo el saldo, una parte, o las unidades elegidas.</summary>
    public double MontoCobrar => EsModoItems
        ? CobroCalculo.Redondear(ItemsPorPagar.Sum(i => i.Subtotal))
        : MontoDelTexto();
    /// <summary>Propina voluntaria: va aparte del saldo de la cuenta.</summary>
    public double Propina => CobroCalculo.Propina(MontoCobrar, PctPropina, ParsearPropina());
    public double TotalARecibir => CobroCalculo.TotalARecibir(MontoCobrar, Propina);

    public double Cambio            => CobroCalculo.Cambio(MontoRecibido, TotalARecibir);
    public bool   HayCambio         => Cambio > 0;
    public double FaltaPorRecibir   => EsMetodoEfectivo ? CobroCalculo.Falta(MontoRecibido, TotalARecibir) : 0;
    public bool   TieneFaltanteEfectivo => FaltaPorRecibir > 0;
    public double Saldo             => UltimoPago?.SaldoPendienteCuenta ?? TotalCobro;
    public bool   PagadoCompleto    => PagoRegistrado && Saldo <= 0;
    public bool   PuedeCobrar       => !IsBusy
                                       && Pedido is not null
                                       && TotalCobro > 0
                                       && MontoCobrar > 0
                                       && MontoCobrar <= TotalCobro + 0.005
                                       && (!EsMetodoEfectivo || MontoRecibido >= TotalARecibir)
                                       && (!EsMetodoTransferencia || TieneComprobante);
    public string SubtituloPantalla
    {
        get
        {
            var mesaTexto = Pedido?.Mesa is not null ? $"Mesa {Pedido.Mesa.Numero}" : "Cobro";
            return Cuenta is not null ? $"{mesaTexto} • Cuenta #{Cuenta.Idcuenta}" : mesaTexto;
        }
    }
    public string ClienteNombreTexto => Pedido?.Cliente?.Nombre ?? "Sin cliente";
    public string HoraAperturaTexto
    {
        get
        {
            var fecha = Cuenta?.FechaApertura ?? Pedido?.Fecha;
            return fecha?.ToString("hh:mm tt") ?? "--:-- --";
        }
    }
    public string CantidadProductosTexto => Pedido is null
                                            ? "0 productos"
                                            : Pedido.CantidadProductos == 1
                                                ? "1 producto"
                                                : $"{Pedido.CantidadProductos} productos";
    public string NotaMinimoEfectivo => $"Debe recibir al menos ${TotalARecibir:0.00}";
    public string TextoBotonCobro   => EsMetodoTransferencia
                                       ? "COBRAR Y SUBIR COMPROBANTE"
                                       : MontoCobrar + 0.005 < TotalCobro
                                           ? $"COBRAR ${TotalARecibir:0.00}"
                                           : "COBRAR Y CERRAR MESA";

    partial void OnPedidoChanged(PedidoResponse? value)
    {
        _ultimaCargaUtc = null;
        _pedidoCargadoId = null;
        ReiniciarEstadoPago(value);
        RefrescarEstadoCobro();
        OnPropertyChanged(nameof(PagadoCompleto));
        MontoStr = value?.Total.ToString("F2") ?? string.Empty;
        MontoRecibido = value?.Total ?? 0;
    }

    private void ReiniciarEstadoPago(PedidoResponse? pedidoActual)
    {
        Cuenta = null;
        TieneCuenta = false;
        UltimoPago = null;
        PagoRegistrado = false;
        Referencia = string.Empty;
        RutaArchivoComprobante = null;
        ImagenComprobante = null;
        SubiendoComprobante = false;
        ComprobanteSubido = false;
        ErrorComprobante = string.Empty;
        IntentosSubida = 0;
        UltimoComprobante = null;
        Mensaje = string.Empty;
        MetodoSeleccionado = "EFECTIVO";
        ModoCobro = "MONTO";
        PartesTotal = 0;
        ParteActual = 1;
        _ajustandoPropina = true;
        PctPropina = null;
        PropinaStr = string.Empty;
        _ajustandoPropina = false;
        ItemsPorPagar.Clear();
        SaldoPendienteActual = pedidoActual?.Total ?? 0;
    }

    partial void OnCuentaChanged(CuentaResponse? value)
    {
    }

    partial void OnSaldoPendienteActualChanged(double value)
    {
        RefrescarEstadoCobro();

        if (!PagoRegistrado && value > 0)
        {
            MontoStr = value.ToString("F2");
            
        }
    }

    partial void OnMontoStrChanged(string value) => RefrescarEstadoCobro();

    partial void OnPctPropinaChanged(int? value) => RefrescarEstadoCobro();

    partial void OnPropinaStrChanged(string value)
    {
        // Escribir un valor a mano reemplaza el porcentaje elegido
        if (!_ajustandoPropina && !string.IsNullOrWhiteSpace(value))
            PctPropina = null;
        RefrescarEstadoCobro();
    }

    partial void OnMetodoSeleccionadoChanged(string value)
    {
        if (value == "EFECTIVO" && MontoRecibido <= 0 && TotalPedido > 0)
            MontoRecibido = TotalPedido;

        OnPropertyChanged(nameof(TieneMontoRecibido));
        RefrescarEstadoCobro();
        OnPropertyChanged(nameof(TextoBotonCobro));
    }

    partial void OnUltimoPagoChanged(PagoResponse? value)
    {
        RefrescarEstadoCobro();
        OnPropertyChanged(nameof(PagadoCompleto));
        RefrescarEstadoComprobante();
    }

    partial void OnPagoRegistradoChanged(bool value)
    {
        OnPropertyChanged(nameof(PagadoCompleto));
    }

    partial void OnRutaArchivoComprobanteChanged(string? value)
    {
        ReiniciarEstadoComprobante();
        RefrescarEstadoComprobante();
        OnPropertyChanged(nameof(PuedeCobrar));
    }

    public PagoViewModel(SessionService session, PagoWorkflowService workflow,
                         PagoComprobanteService comprobantes, PagoValidationService validation)
    {
        _session = session;
        _workflow = workflow;
        _comprobantes = comprobantes;
        _validation = validation;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // COMMANDS
    // ─────────────────────────────────────────────────────────────────────────

    [RelayCommand]
    public async Task CargarAsync()
    {
        await CargarInternoAsync(force: true);
    }

    public Task CargarSiEsNecesarioAsync()
        => CargarInternoAsync(force: false);

    private async Task CargarInternoAsync(bool force)
    {
        if (Pedido is null) return;
        if (!await _refreshLock.WaitAsync(0))
            return;

        var cambioDePedido = _pedidoCargadoId != Pedido.Idpedido;
        if (!force && !cambioDePedido && _ultimaCargaUtc is not null && DateTimeOffset.UtcNow - _ultimaCargaUtc < VentanaMinimaRecarga)
        {
            _refreshLock.Release();
            return;
        }

        IsBusy = true;
        Mensaje = string.Empty;
        try
        {
            var contexto = await _workflow.CargarContextoAsync(Pedido);
            Cuenta = contexto.cuenta;
            TieneCuenta = Cuenta is not null;
            SaldoPendienteActual = contexto.saldoPendiente;
            _pedidoCargadoId = Pedido.Idpedido;
            _ultimaCargaUtc = DateTimeOffset.UtcNow;
        }
        catch { /* cuenta aún no creada */ }
        finally
        {
            IsBusy = false;
            _refreshLock.Release();
        }
    }

    [RelayCommand]
    public async Task PagarAsync()
    {
        if (Pedido is null) return;
        var pedidoActual = Pedido;
        var parseoMonto = _validation.ParsearMonto(MontoStr);
        if (!parseoMonto.EsValido)
        {
            Mensaje = parseoMonto.Mensaje;
            return;
        }

        var monto = parseoMonto.Monto;

        IsBusy = true;
        Mensaje = string.Empty;
        try
        {
            var usuario = _session.Username ?? "desconocido";
            var cobro = await _workflow.RegistrarCobroAsync(
                pedidoActual,
                Cuenta,
                Math.Min(monto, TotalCobro),
                MetodoSeleccionado,
                usuario,
                Referencia);

            Cuenta = cobro.Cuenta;
            TieneCuenta = true;
            SaldoPendienteActual = cobro.Pago.SaldoPendienteCuenta;
            UltimoPago = cobro.Pago;
            PagoRegistrado = true;
            if (cobro.PagoCompleto)
            {
                var cierre = await _workflow.CerrarMesaCobradaAsync(cobro.Cuenta, pedidoActual);
                pedidoActual.Mesa = cierre.MesaLiberada;
                NotificarPedidoActualizado();
                Mensaje = (cierre.MesaLiberada?.Estado ?? true)
                    ? "¡Pago completado! Cuenta cerrada."
                    : "¡Pago completado! La mesa se libera al entregar los pedidos pendientes.";
            }
            else
            {
                Mensaje = $"Pago registrado. Saldo pendiente: ${Saldo:F2}";
            }
        }
        catch (Exception ex)
        {
            Mensaje = $"Error: {ex.Message}";
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    public void SeleccionarMetodo(string metodo) => MetodoSeleccionado = metodo;

    // ── Dividir la cuenta ─────────────────────────────────────────

    /// <summary>Cambia entre cobrar por monto (todo o partes iguales) o por productos.</summary>
    [RelayCommand]
    public async Task SeleccionarModoAsync(string modo)
    {
        var nuevo = modo == "ITEMS" ? "ITEMS" : "MONTO";
        if (nuevo == ModoCobro) return;

        ModoCobro = nuevo;
        PartesTotal = 0;
        ParteActual = 1;
        Mensaje = string.Empty;

        if (EsModoItems)
            await CargarItemsPorPagarAsync();
        else
            AplicarMontoSugerido();
        RefrescarEstadoCobro();
    }

    /// <summary>Divide la cuenta en N partes iguales (1 = cobrar todo).</summary>
    [RelayCommand]
    public void Dividir(string partes)
    {
        if (!int.TryParse(partes, out var n)) return;

        ModoCobro = "MONTO";
        PartesTotal = n > 1 ? n : 0;
        ParteActual = 1;
        Mensaje = string.Empty;
        AplicarMontoSugerido();
    }

    [RelayCommand]
    public void AumentarItem(ItemPorPagar? item)
    {
        if (item is null || !item.PuedeAumentar) return;
        item.Cantidad++;
        RefrescarEstadoCobro();
    }

    [RelayCommand]
    public void DisminuirItem(ItemPorPagar? item)
    {
        if (item is null || !item.PuedeDisminuir) return;
        item.Cantidad--;
        RefrescarEstadoCobro();
    }

    // ── Propina y efectivo ────────────────────────────────────────

    /// <summary>Elige el porcentaje de propina (0 = sin propina).</summary>
    [RelayCommand]
    public void SeleccionarPropina(string porcentaje)
    {
        if (!int.TryParse(porcentaje, out var pct)) return;

        _ajustandoPropina = true;
        try
        {
            PropinaStr = string.Empty;
            PctPropina = pct;
        }
        finally { _ajustandoPropina = false; }
        RefrescarEstadoCobro();
    }

    /// <summary>Atajos de efectivo: "EXACTO" o el valor de un billete.</summary>
    [RelayCommand]
    public void SeleccionarBillete(string valor)
    {
        if (valor == "EXACTO")
            MontoRecibido = TotalARecibir;
        else if (double.TryParse(valor, NumberStyles.Any, CultureInfo.InvariantCulture, out var billete))
            MontoRecibido = billete;
    }

    /// <summary>
    /// Flujo completo: registrar pago + subir comprobante (si es TRANSFERENCIA) + cerrar mesa.
    /// </summary>
    private static string TextoMesaCobrada(PagoCierreMesaResult cierre)
        => (cierre.MesaLiberada?.Estado ?? true)
            ? "¡Mesa cobrada y liberada!"
            : "¡Cuenta cobrada! La mesa se libera al entregar los pedidos pendientes.";

    [RelayCommand]
    public async Task CobrarYCerrarMesaAsync()
    {
        if (Pedido is null) return;
        var pedidoActual = Pedido;

        if (MontoCobrar <= 0)
        {
            Mensaje = EsModoItems ? "Elige al menos un producto para cobrar." : "Ingresa el monto a cobrar.";
            return;
        }
        if (MontoCobrar > TotalCobro + 0.005)
        {
            Mensaje = $"El monto no puede superar el saldo pendiente (${TotalCobro:F2}).";
            return;
        }

        var validacion = _validation.ValidarCobro(new PagoCobroValidationInput(
            true,
            MontoCobrar,
            EsMetodoEfectivo,
            MontoRecibido,
            FaltaPorRecibir,
            EsMetodoTransferencia,
            TieneComprobante,
            Propina));

        if (!validacion.EsValido)
        {
            Mensaje = validacion.Mensaje;
            return;
        }

        IsBusy = true;
        Mensaje = string.Empty;
        try
        {
            if (TotalCobro <= 0)
            {
                Mensaje = "Esta cuenta ya no tiene saldo pendiente.";
                return;
            }

            var usuario = _session.Username ?? "desconocido";
            CuentaResponse? cuentaActual = Cuenta;
            if (UltimoPago is null || UltimoPago.SaldoPendienteCuenta > 0 || cuentaActual is null)
            {
                var cobro = await _workflow.RegistrarCobroAsync(
                    pedidoActual,
                    Cuenta,
                    MontoCobrar,
                    MetodoSeleccionado,
                    usuario,
                    Referencia,
                    Propina,
                    ItemsParaApi());

                cuentaActual = cobro.Cuenta;
                Cuenta = cobro.Cuenta;
                TieneCuenta = true;
                SaldoPendienteActual = cobro.Pago.SaldoPendienteCuenta;
                UltimoPago = cobro.Pago;
            }

            if (cuentaActual is null)
                return;

            // Subir comprobante si es TRANSFERENCIA y hay foto capturada
            if (MetodoSeleccionado == "TRANSFERENCIA" && TieneComprobante)
            {
                var pagoActual = UltimoPago;
                if (pagoActual is null)
                    return;

                var subidaExitosa = await SubirComprobanteInternoAsync(cuentaActual.Idcuenta, pagoActual.Idpago, usuario);
                if (!subidaExitosa)
                {
                    PagoRegistrado = true;
                    Mensaje = "Pago registrado, pero el comprobante no se subió a Dropbox. Reintenta la subida antes de cerrar la mesa.";
                    return;
                }
            }

            // Cuenta dividida o pago parcial: queda saldo, asi que no se cierra la mesa. Se prepara la siguiente parte.
            if (SaldoPendienteActual > 0.005)
            {
                var cambioParcial = HayCambio ? $" Cambio a entregar: ${Cambio:F2}" : string.Empty;
                var restante = SaldoPendienteActual;
                await PrepararSiguienteCobroAsync();
                Mensaje = $"Pago registrado. Saldo pendiente: ${restante:F2}.{cambioParcial}";
                return;
            }

            var cierre = await _workflow.CerrarMesaCobradaAsync(cuentaActual, pedidoActual);
            pedidoActual.Mesa = cierre.MesaLiberada;
            NotificarPedidoActualizado();
            PagoRegistrado = true;
            Mensaje = EsMetodoTransferencia
                ? "¡Mesa cobrada! Comprobante guardado en Dropbox."
                : HayCambio
                    ? $"{TextoMesaCobrada(cierre)} Cambio a entregar: ${Cambio:F2}"
                    : TextoMesaCobrada(cierre);
        }
        catch (Exception ex)
        {
            Mensaje = $"Error: {ex.Message}";
        }
        finally { IsBusy = false; }
    }

    /// <summary>
    /// Captura foto con la cámara, la comprime y actualiza la preview.
    /// </summary>
    [RelayCommand]
    public async Task CapturarComprobanteAsync()
    {
        try
        {
            var archivo = await _comprobantes.CapturarDesdeCamaraAsync();
            if (archivo is null) return;

            AplicarArchivoComprobante(archivo);
        }
        catch (FeatureNotSupportedException)
        {
            await Shell.Current.DisplayAlertAsync("No disponible",
                "La cámara no está disponible en este dispositivo.", "OK");
        }
        catch (PermissionException)
        {
            await Shell.Current.DisplayAlertAsync("Permiso denegado",
                "Se necesita permiso de cámara para tomar el comprobante.", "OK");
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error",
                $"No se pudo capturar la foto: {ex.Message}", "OK");
        }
    }

    /// <summary>
    /// Subida manual del comprobante (permite reintentar si falla).
    /// Requiere que ya exista un <see cref="UltimoPago"/> registrado.
    /// </summary>
    [RelayCommand(CanExecute = nameof(PuedeSubirComprobante))]
    public async Task SubirComprobanteAsync()
    {
        if (UltimoPago is null || Cuenta is null)
        {
            ErrorComprobante = "Primero registra el pago antes de subir el comprobante.";
            Mensaje = ErrorComprobante;
            return;
        }
        var usuario = _session.Username ?? "desconocido";
        await SubirComprobanteInternoAsync(Cuenta.Idcuenta, UltimoPago.Idpago, usuario);
    }

    /// <summary>
    /// Permite al cajero seleccionar una foto existente de la galería.
    /// </summary>
    [RelayCommand]
    public async Task SeleccionarFotoGaleriaAsync()
    {
        try
        {
            var archivo = await _comprobantes.SeleccionarDesdeGaleriaAsync();
            if (archivo is null) return;

            AplicarArchivoComprobante(archivo);
        }
        catch (PermissionException)
        {
            await Shell.Current.DisplayAlertAsync("Permiso denegado",
                "Se necesita permiso de galería para seleccionar el comprobante.", "OK");
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error",
                $"No se pudo seleccionar la foto: {ex.Message}", "OK");
        }
    }

    [RelayCommand]
    public async Task Volver() => await Shell.Current.GoToAsync("..");

    private double MontoDelTexto()
    {
        var r = _validation.ParsearMonto(MontoStr ?? string.Empty);
        return r.EsValido ? CobroCalculo.Redondear(r.Monto) : 0;
    }

    private double ParsearPropina()
    {
        if (string.IsNullOrWhiteSpace(PropinaStr)) return 0;
        var ok = double.TryParse(PropinaStr.Replace(',', '.'), NumberStyles.Any, CultureInfo.InvariantCulture, out var valor);
        return ok && valor > 0 ? valor : 0;
    }

    private List<PagoItemRequest>? ItemsParaApi()
        => EsModoItems
            ? ItemsPorPagar.Where(i => i.Cantidad > 0)
                .Select(i => new PagoItemRequest { Iddetalle = i.Iddetalle, Cantidad = i.Cantidad })
                .ToList()
            : null;

    /// <summary>Monto de la parte actual: el saldo repartido entre las partes que faltan.</summary>
    private void AplicarMontoSugerido()
    {
        var restantes = CobroCalculo.PartesRestantes(PartesTotal, ParteActual);
        MontoStr = CobroCalculo.MontoSugerido(TotalCobro, restantes).ToString("F2", CultureInfo.InvariantCulture);
        RefrescarEstadoCobro();
    }

    private async Task CargarItemsPorPagarAsync()
    {
        if (Cuenta is null)
        {
            Mensaje = "Aun no hay una cuenta con productos para dividir.";
            return;
        }

        try
        {
            var items = await _workflow.ObtenerItemsPendientesAsync(Cuenta);
            ItemsPorPagar.Clear();
            foreach (var item in items)
                ItemsPorPagar.Add(ItemPorPagar.Desde(item));
        }
        catch (Exception ex)
        {
            Mensaje = $"No se pudieron cargar los productos: {ex.Message}";
        }
        RefrescarEstadoCobro();
    }

    /// <summary>Tras cobrar una parte con saldo restante: limpia lo de esa persona y deja lista la siguiente.</summary>
    private async Task PrepararSiguienteCobroAsync()
    {
        if (PartesTotal > 0)
        {
            ParteActual++;
            if (ParteActual > PartesTotal)
            {
                PartesTotal = 0;
                ParteActual = 1;
            }
        }

        _ajustandoPropina = true;
        PropinaStr = string.Empty;
        _ajustandoPropina = false;
        RutaArchivoComprobante = null;   // el comprobante era del pago anterior

        if (EsModoItems)
            await CargarItemsPorPagarAsync();
        else
            AplicarMontoSugerido();

        MontoRecibido = TotalARecibir;
    }

    private void RefrescarEstadoCobro()
    {
        OnPropertyChanged(nameof(MontoCobrar));
        OnPropertyChanged(nameof(Propina));
        OnPropertyChanged(nameof(TotalARecibir));
        OnPropertyChanged(nameof(TextoBotonCobro));
        OnPropertyChanged(nameof(TotalCobro));
        OnPropertyChanged(nameof(Saldo));
        OnPropertyChanged(nameof(Cambio));
        OnPropertyChanged(nameof(HayCambio));
        OnPropertyChanged(nameof(FaltaPorRecibir));
        OnPropertyChanged(nameof(TieneFaltanteEfectivo));
        OnPropertyChanged(nameof(PuedeCobrar));
        OnPropertyChanged(nameof(NotaMinimoEfectivo));
    }

    private void RefrescarEstadoComprobante()
    {
        OnPropertyChanged(nameof(TieneComprobante));
        OnPropertyChanged(nameof(PuedeSubirComprobante));
    }

    private void AplicarArchivoComprobante(PagoComprobanteArchivo archivo)
    {
        RutaArchivoComprobante = archivo.RutaArchivo;
        ImagenComprobante = archivo.VistaPrevia;
    }

    private void NotificarPedidoActualizado()
    {
        OnPropertyChanged(nameof(Pedido));
        OnPropertyChanged(nameof(Consumo));
        OnPropertyChanged(nameof(TotalPedido));
        OnPropertyChanged(nameof(ClienteNombreTexto));
        OnPropertyChanged(nameof(CantidadProductosTexto));
        OnPropertyChanged(nameof(SubtituloPantalla));
        OnPropertyChanged(nameof(HoraAperturaTexto));
    }

    private void ReiniciarEstadoComprobante()
    {
        ComprobanteSubido = false;
        ErrorComprobante = string.Empty;
        IntentosSubida = 0;
        UltimoComprobante = null;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // LÓGICA INTERNA
    // ─────────────────────────────────────────────────────────────────────────

    private async Task<bool> SubirComprobanteInternoAsync(int idCuenta, int idPago, string usuario)
    {
        if (string.IsNullOrEmpty(RutaArchivoComprobante)) return false;

        SubiendoComprobante = true;
        ErrorComprobante    = string.Empty;
        IntentosSubida++;

        try
        {
            var resultado = await _comprobantes.SubirAsync(
                idCuenta,
                idPago,
                RutaArchivoComprobante,
                usuario,
                IntentosSubida);

            if (!resultado.Exitoso)
            {
                ErrorComprobante = resultado.Error ?? "No se pudo subir el comprobante.";
                return false;
            }

            UltimoComprobante = resultado.Comprobante;
            ComprobanteSubido = true;
            ErrorComprobante  = string.Empty;
            return true;
        }
        catch (Exception ex)
        {
            ErrorComprobante = $"Error al subir comprobante: {ex.Message}";
            System.Diagnostics.Debug.WriteLine($"[Comprobante] Error: {ex}");
        }
        finally
        {
            SubiendoComprobante = false;
        }

        return false;
    }

}
