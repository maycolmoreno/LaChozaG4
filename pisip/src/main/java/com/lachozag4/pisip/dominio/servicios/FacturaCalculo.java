package com.lachozag4.pisip.dominio.servicios;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Convierte las lineas de una venta, cuyos precios YA incluyen IVA, en los valores que pide la factura del SRI:
 * precio unitario sin IVA, base imponible e IVA por linea y por tarifa. Todo a centavos.
 */
public final class FacturaCalculo {

	private FacturaCalculo() {
	}

	public record LineaVenta(String codigo, String descripcion, int cantidad, double precioConIva, double tarifaIva) {
	}

	public record LineaCalculada(String codigo, String descripcion, int cantidad, double precioUnitarioSinIva,
			double baseSinIva, double tarifaIva, String codigoPorcentaje, double iva) {
	}

	public record ImpuestoTotal(String codigoPorcentaje, double tarifa, double base, double valor) {
	}

	public record Resultado(List<LineaCalculada> lineas, List<ImpuestoTotal> impuestos, double totalSinImpuestos,
			double totalIva, double importeTotal) {
	}

	/** Codigo de porcentaje de IVA segun la tabla del SRI. */
	public static String codigoPorcentaje(double tarifa) {
		if (tarifa == 0) return "0";
		if (tarifa == 5) return "5";
		if (tarifa == 12) return "2";
		if (tarifa == 13) return "10";
		if (tarifa == 14) return "3";
		if (tarifa == 15) return "4";
		throw new IllegalArgumentException("La tarifa de IVA " + tarifa + " % no se puede facturar");
	}

	public static Resultado calcular(List<LineaVenta> ventas) {
		if (ventas == null || ventas.isEmpty())
			throw new IllegalArgumentException("No hay productos para facturar");

		// Agrupa por tarifa conservando el orden de las lineas dentro de cada una
		Map<Double, List<LineaVenta>> porTarifa = new TreeMap<>();
		Map<Double, List<Integer>> posiciones = new TreeMap<>();
		int posicion = 0;
		for (LineaVenta v : ventas) {
			if (v.cantidad() <= 0)
				throw new IllegalArgumentException("La cantidad de '" + v.descripcion() + "' debe ser mayor a 0");
			porTarifa.computeIfAbsent(v.tarifaIva(), t -> new ArrayList<>()).add(v);
			posiciones.computeIfAbsent(v.tarifaIva(), t -> new ArrayList<>()).add(posicion++);
		}

		// Las lineas de la factura salen en el mismo orden en que se vendieron
		LineaCalculada[] enOrden = new LineaCalculada[ventas.size()];
		List<ImpuestoTotal> impuestos = new ArrayList<>();
		double totalBase = 0;
		double totalIva = 0;

		for (var grupo : porTarifa.entrySet()) {
			double tarifa = grupo.getKey();
			String codigo = codigoPorcentaje(tarifa);
			double divisor = 1 + tarifa / 100.0;

			double importeGrupo = 0;
			for (LineaVenta v : grupo.getValue())
				importeGrupo += redondear(v.cantidad() * v.precioConIva());
			importeGrupo = redondear(importeGrupo);

			// Base del grupo: se busca la que, con su IVA, da exactamente lo cobrado (evita diferencias de centavos)
			double base0 = redondear(importeGrupo / divisor);
			double base = base0;
			double valor = redondear(base0 * tarifa / 100.0);
			for (int ajuste : new int[] { 0, 1, -1, 2, -2 }) {
				double b = redondear(base0 + ajuste * 0.01);
				double v = redondear(b * tarifa / 100.0);
				if (redondear(b + v) == importeGrupo) {
					base = b;
					valor = v;
					break;
				}
			}

			// Bases por linea; la diferencia de redondeo se absorbe en la linea mayor para que sumen la base del grupo
			List<Double> bases = new ArrayList<>();
			double suma = 0;
			for (LineaVenta v : grupo.getValue()) {
				double b = redondear(redondear(v.cantidad() * v.precioConIva()) / divisor);
				bases.add(b);
				suma += b;
			}
			double diferencia = redondear(base - suma);
			if (diferencia != 0) {
				int mayor = 0;
				for (int i = 1; i < bases.size(); i++)
					if (bases.get(i) > bases.get(mayor)) mayor = i;
				bases.set(mayor, redondear(bases.get(mayor) + diferencia));
			}

			for (int i = 0; i < grupo.getValue().size(); i++) {
				LineaVenta v = grupo.getValue().get(i);
				double b = bases.get(i);
				enOrden[posiciones.get(tarifa).get(i)] = new LineaCalculada(v.codigo(), v.descripcion(), v.cantidad(),
						Math.round(b / v.cantidad() * 1_000_000.0) / 1_000_000.0, b, tarifa, codigo,
						redondear(b * tarifa / 100.0));
			}

			impuestos.add(new ImpuestoTotal(codigo, tarifa, base, valor));
			totalBase += base;
			totalIva += valor;
		}

		totalBase = redondear(totalBase);
		totalIva = redondear(totalIva);
		List<LineaCalculada> lineas = List.of(enOrden);
		return new Resultado(lineas, impuestos, totalBase, totalIva, redondear(totalBase + totalIva));
	}

	public static double redondear(double valor) {
		return Math.round(valor * 100.0) / 100.0;
	}
}
