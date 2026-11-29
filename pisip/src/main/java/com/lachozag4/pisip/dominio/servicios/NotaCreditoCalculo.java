package com.lachozag4.pisip.dominio.servicios;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.ImpuestoTotal;

/**
 * Calcula una nota de credito sobre las lineas de una factura ya emitida: que se acredita (todo o por lineas y
 * cantidades), con cuanta base e IVA. Las lineas acreditadas antes cuentan: nunca se acredita mas de lo facturado.
 */
public final class NotaCreditoCalculo {

	private NotaCreditoCalculo() {
	}

	/** Linea de la factura original (indice desde 1, en el orden del XML). */
	public record LineaFactura(int indice, String codigo, String descripcion, int cantidad, double precioUnitario,
			double baseTotal, double tarifa, String codigoPorcentaje) {
	}

	/** Lo que el cajero quiere acreditar de una linea. */
	public record Seleccion(int indice, int cantidad) {
	}

	/** Cuanto queda por acreditar de una linea (para mostrarlo al elegir). */
	public record LineaDisponible(int indice, String descripcion, int cantidad, int acreditado, int disponible,
			double precioConIva) {
	}

	public record LineaNc(int indice, String codigo, String descripcion, int cantidad, double precioUnitario,
			double base, double tarifa, String codigoPorcentaje, double iva) {
	}

	public record Resultado(List<LineaNc> lineas, List<ImpuestoTotal> impuestos, double totalSinImpuestos,
			double totalIva, double valorModificacion) {
	}

	public static List<LineaDisponible> disponibles(List<LineaFactura> factura, Map<Integer, Integer> acreditado) {
		List<LineaDisponible> lista = new ArrayList<>();
		for (LineaFactura l : factura) {
			int ya = acreditado.getOrDefault(l.indice(), 0);
			double conIva = FacturaCalculo.redondear(l.precioUnitario() * (1 + l.tarifa() / 100.0));
			lista.add(new LineaDisponible(l.indice(), l.descripcion(), l.cantidad(), ya, Math.max(0, l.cantidad() - ya),
					conIva));
		}
		return lista;
	}

	/**
	 * @param acreditado cantidad ya acreditada por linea (indice -> cantidad)
	 * @param selecciones lo que se acredita; vacio = todo lo que aun queda de la factura
	 */
	public static Resultado calcular(List<LineaFactura> factura, Map<Integer, Integer> acreditado,
			List<Seleccion> selecciones) {
		Map<Integer, LineaFactura> porIndice = new LinkedHashMap<>();
		for (LineaFactura l : factura) porIndice.put(l.indice(), l);

		Map<Integer, Integer> pedido = new LinkedHashMap<>();
		if (selecciones == null || selecciones.isEmpty()) {
			for (LineaFactura l : factura) {
				int resto = l.cantidad() - acreditado.getOrDefault(l.indice(), 0);
				if (resto > 0) pedido.put(l.indice(), resto);
			}
		} else {
			for (Seleccion s : selecciones) {
				if (!porIndice.containsKey(s.indice()))
					throw new IllegalArgumentException("Una de las líneas no pertenece a la factura");
				if (s.cantidad() <= 0)
					throw new IllegalArgumentException("La cantidad a acreditar debe ser mayor a 0");
				pedido.merge(s.indice(), s.cantidad(), Integer::sum);
			}
			for (var e : pedido.entrySet()) {
				LineaFactura l = porIndice.get(e.getKey());
				int resto = l.cantidad() - acreditado.getOrDefault(l.indice(), 0);
				if (e.getValue() > resto)
					throw new IllegalArgumentException("De '" + l.descripcion() + "' solo se puede acreditar " + resto
							+ (resto == 1 ? " unidad" : " unidades"));
			}
		}
		if (pedido.isEmpty())
			throw new IllegalArgumentException("Esta factura ya fue acreditada por completo");

		List<LineaNc> lineas = new ArrayList<>();
		Map<Double, Double> basePorTarifa = new TreeMap<>();
		Map<Double, String> codigoPorTarifa = new TreeMap<>();
		for (var e : pedido.entrySet()) {
			LineaFactura l = porIndice.get(e.getKey());
			int cantidad = e.getValue();
			int ya = acreditado.getOrDefault(l.indice(), 0);
			double base;
			if (cantidad == l.cantidad()) {
				base = l.baseTotal();
			} else if (ya + cantidad == l.cantidad()) {
				// lo ultimo que queda: se completa la base de la linea sin pasarse por redondeo
				base = FacturaCalculo.redondear(l.baseTotal() - FacturaCalculo.redondear(ya * l.precioUnitario()));
			} else {
				base = FacturaCalculo.redondear(cantidad * l.precioUnitario());
			}
			lineas.add(new LineaNc(l.indice(), l.codigo(), l.descripcion(), cantidad, l.precioUnitario(), base,
					l.tarifa(), l.codigoPorcentaje(), FacturaCalculo.redondear(base * l.tarifa() / 100.0)));
			basePorTarifa.merge(l.tarifa(), base, Double::sum);
			codigoPorTarifa.put(l.tarifa(), l.codigoPorcentaje());
		}

		List<ImpuestoTotal> impuestos = new ArrayList<>();
		double totalBase = 0;
		double totalIva = 0;
		for (var e : basePorTarifa.entrySet()) {
			double base = FacturaCalculo.redondear(e.getValue());
			double valor = FacturaCalculo.redondear(base * e.getKey() / 100.0);
			impuestos.add(new ImpuestoTotal(codigoPorTarifa.get(e.getKey()), e.getKey(), base, valor));
			totalBase += base;
			totalIva += valor;
		}
		totalBase = FacturaCalculo.redondear(totalBase);
		totalIva = FacturaCalculo.redondear(totalIva);
		return new Resultado(lineas, impuestos, totalBase, totalIva, FacturaCalculo.redondear(totalBase + totalIva));
	}
}
