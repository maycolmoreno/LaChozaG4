package com.choza.consumochoza.modelo;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import lombok.Data;

/** Datos de la factura para imprimirla (RIDE), leidos del XML firmado que se envio al SRI. */
@Data
public class RideFactura {

    @Data
    public static class Linea {
        private String codigo;
        private String descripcion;
        private String cantidad;
        private String precioUnitario;
        private String descuento;
        private String total;
    }

    @Data
    public static class Par {
        private final String etiqueta;
        private final String valor;
    }

    private String razonSocial;
    private String nombreComercial;
    private String ruc;
    private String direccionMatriz;
    private String contribuyenteRimpe;
    private String ambiente;
    private String numero;
    private String claveAcceso;
    private String fechaEmision;
    private String razonSocialComprador;
    private String identificacionComprador;
    private String direccionComprador;
    private String totalSinImpuestos;
    private String importeTotal;
    private List<Linea> detalles = new ArrayList<>();
    /** Subtotal por tarifa: "SUBTOTAL 15%" -> 3.48 */
    private List<Par> subtotales = new ArrayList<>();
    private List<Par> impuestos = new ArrayList<>();
    private List<Par> pagos = new ArrayList<>();
    private List<Par> adicional = new ArrayList<>();

    private static final Map<String, String> TARIFAS = Map.of("0", "0%", "2", "12%", "3", "14%", "4", "15%", "5", "5%",
            "6", "NO OBJETO", "7", "EXENTO", "10", "13%");
    private static final Map<String, String> FORMAS_PAGO = Map.of(
            "01", "SIN UTILIZACIÓN DEL SISTEMA FINANCIERO", "16", "TARJETA DE DÉBITO", "17", "DINERO ELECTRÓNICO",
            "18", "TARJETA PREPAGO", "19", "TARJETA DE CRÉDITO", "20", "OTROS CON UTILIZACIÓN DEL SISTEMA FINANCIERO",
            "21", "ENDOSO DE TÍTULOS");

    public static RideFactura desde(String xml) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document doc = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            Element raiz = doc.getDocumentElement();
            Element trib = hijo(raiz, "infoTributaria");
            Element info = hijo(raiz, "infoFactura");

            RideFactura r = new RideFactura();
            r.razonSocial = texto(trib, "razonSocial");
            r.nombreComercial = texto(trib, "nombreComercial");
            r.ruc = texto(trib, "ruc");
            r.direccionMatriz = texto(trib, "dirMatriz");
            r.contribuyenteRimpe = texto(trib, "contribuyenteRimpe");
            r.ambiente = "2".equals(texto(trib, "ambiente")) ? "PRODUCCIÓN" : "PRUEBAS";
            r.numero = texto(trib, "estab") + "-" + texto(trib, "ptoEmi") + "-" + texto(trib, "secuencial");
            r.claveAcceso = texto(trib, "claveAcceso");

            r.fechaEmision = texto(info, "fechaEmision");
            r.razonSocialComprador = texto(info, "razonSocialComprador");
            r.identificacionComprador = texto(info, "identificacionComprador");
            r.direccionComprador = texto(info, "direccionComprador");
            r.totalSinImpuestos = texto(info, "totalSinImpuestos");
            r.importeTotal = texto(info, "importeTotal");

            for (Element ti : hijos(hijo(info, "totalConImpuestos"), "totalImpuesto")) {
                String tarifa = TARIFAS.getOrDefault(texto(ti, "codigoPorcentaje"), texto(ti, "codigoPorcentaje"));
                r.subtotales.add(new Par("SUBTOTAL " + tarifa, texto(ti, "baseImponible")));
                r.impuestos.add(new Par("IVA " + tarifa, texto(ti, "valor")));
            }
            for (Element p : hijos(hijo(info, "pagos"), "pago")) {
                r.pagos.add(new Par(FORMAS_PAGO.getOrDefault(texto(p, "formaPago"), texto(p, "formaPago")),
                        texto(p, "total")));
            }
            for (Element d : hijos(hijo(raiz, "detalles"), "detalle")) {
                Linea l = new Linea();
                l.codigo = texto(d, "codigoPrincipal");
                l.descripcion = texto(d, "descripcion");
                l.cantidad = texto(d, "cantidad");
                l.precioUnitario = texto(d, "precioUnitario");
                l.descuento = texto(d, "descuento");
                l.total = texto(d, "precioTotalSinImpuesto");
                r.detalles.add(l);
            }
            for (Element c : hijos(hijo(raiz, "infoAdicional"), "campoAdicional")) {
                r.adicional.add(new Par(c.getAttribute("nombre"), c.getTextContent()));
            }
            return r;
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo leer el XML de la factura", e);
        }
    }

    private static Element hijo(Element padre, String nombre) {
        if (padre == null) return null;
        for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling())
            if (n.getNodeType() == Node.ELEMENT_NODE && nombre.equals(n.getNodeName())) return (Element) n;
        return null;
    }

    private static List<Element> hijos(Element padre, String nombre) {
        List<Element> lista = new ArrayList<>();
        if (padre == null) return lista;
        NodeList nl = padre.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++)
            if (nl.item(i).getNodeType() == Node.ELEMENT_NODE && nombre.equals(nl.item(i).getNodeName()))
                lista.add((Element) nl.item(i));
        return lista;
    }

    private static String texto(Element padre, String nombre) {
        Element e = hijo(padre, nombre);
        return e == null ? "" : e.getTextContent();
    }
}
