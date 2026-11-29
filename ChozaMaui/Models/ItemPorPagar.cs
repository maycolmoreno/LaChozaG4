using CommunityToolkit.Mvvm.ComponentModel;

namespace ChozaMaui.Models;

/// <summary>
/// Linea de la cuenta con las unidades que aun faltan por pagar, para dividir la cuenta por productos:
/// cada comensal elige cuantas unidades paga.
/// </summary>
public partial class ItemPorPagar : ObservableObject
{
    public int Iddetalle { get; init; }
    public string Producto { get; init; } = string.Empty;
    public int Pendiente { get; init; }
    public double PrecioUnitario { get; init; }

    /// <summary>Unidades que se pagan ahora (0 a Pendiente).</summary>
    [ObservableProperty]
    [NotifyPropertyChangedFor(nameof(Subtotal))]
    [NotifyPropertyChangedFor(nameof(PuedeAumentar))]
    [NotifyPropertyChangedFor(nameof(PuedeDisminuir))]
    private int cantidad;

    public double Subtotal => Cantidad * PrecioUnitario;
    public bool PuedeAumentar => Cantidad < Pendiente;
    public bool PuedeDisminuir => Cantidad > 0;
    public string PrecioTexto => $"${PrecioUnitario:F2}";
    public string PendienteTexto => Pendiente == 1 ? "queda 1" : $"quedan {Pendiente}";

    public static ItemPorPagar Desde(ItemPendienteResponse origen) => new()
    {
        Iddetalle = origen.Iddetalle,
        Producto = origen.Producto,
        Pendiente = origen.Pendiente,
        PrecioUnitario = origen.PrecioUnitario
    };
}
