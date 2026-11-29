namespace ChozaMaui.Services;

/// <summary>
/// Calculos del cobro: monto de cada parte al dividir la cuenta, propina y cambio. Son funciones puras (sin MAUI)
/// con las mismas reglas que la ventana de cobro de la web.
/// </summary>
public static class CobroCalculo
{
    public static double Redondear(double valor)
        => Math.Round(valor, 2, MidpointRounding.AwayFromZero);

    /// <summary>
    /// Partes que faltan por cobrar, contando la actual. 0 partes totales significa que la cuenta no se divide.
    /// </summary>
    public static int PartesRestantes(int partesTotal, int parteActual)
        => partesTotal <= 0 ? 1 : Math.Max(1, partesTotal - parteActual + 1);

    /// <summary>Monto sugerido: el saldo repartido entre las partes que faltan; la ultima parte es el saldo exacto.</summary>
    public static double MontoSugerido(double saldo, int partesRestantes)
        => partesRestantes <= 1 ? Redondear(saldo) : Redondear(saldo / partesRestantes);

    /// <summary>
    /// Propina: un porcentaje del monto que se cobra en este momento, o el valor escrito a mano si no hay porcentaje.
    /// Nunca es negativa. No forma parte del saldo de la cuenta.
    /// </summary>
    public static double Propina(double monto, int? porcentaje, double propinaManual)
        => porcentaje.HasValue
            ? Redondear(monto * porcentaje.Value / 100.0)
            : Math.Max(0, Redondear(propinaManual));

    /// <summary>Lo que entrega el cliente: el monto de la cuenta mas la propina.</summary>
    public static double TotalARecibir(double monto, double propina)
        => Redondear(monto + propina);

    public static double Cambio(double recibido, double totalARecibir)
        => recibido > totalARecibir ? Redondear(recibido - totalARecibir) : 0;

    public static double Falta(double recibido, double totalARecibir)
        => recibido < totalARecibir ? Redondear(totalARecibir - recibido) : 0;
}
