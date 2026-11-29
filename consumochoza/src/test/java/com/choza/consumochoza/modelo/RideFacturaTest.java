package com.choza.consumochoza.modelo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RideFacturaTest {

    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><factura id=\"comprobante\" version=\"1.1.0\">"
            + "<infoTributaria><ambiente>1</ambiente><tipoEmision>1</tipoEmision><razonSocial>La Choza &amp; Cía</razonSocial>"
            + "<nombreComercial>La Choza</nombreComercial><ruc>1105750077001</ruc><claveAcceso>2110201101179214673900110020010000000011234567813</claveAcceso>"
            + "<codDoc>01</codDoc><estab>001</estab><ptoEmi>001</ptoEmi><secuencial>000000007</secuencial><dirMatriz>Calle 1</dirMatriz>"
            + "<contribuyenteRimpe>CONTRIBUYENTE RÉGIMEN RIMPE</contribuyenteRimpe></infoTributaria>"
            + "<infoFactura><fechaEmision>29/11/2026</fechaEmision><dirEstablecimiento>Calle 1</dirEstablecimiento>"
            + "<obligadoContabilidad>NO</obligadoContabilidad><tipoIdentificacionComprador>07</tipoIdentificacionComprador>"
            + "<razonSocialComprador>CONSUMIDOR FINAL</razonSocialComprador><identificacionComprador>9999999999999</identificacionComprador>"
            + "<totalSinImpuestos>5.00</totalSinImpuestos><totalDescuento>0.00</totalDescuento><totalConImpuestos>"
            + "<totalImpuesto><codigo>2</codigo><codigoPorcentaje>4</codigoPorcentaje><baseImponible>3.48</baseImponible><valor>0.52</valor></totalImpuesto>"
            + "<totalImpuesto><codigo>2</codigo><codigoPorcentaje>0</codigoPorcentaje><baseImponible>1.00</baseImponible><valor>0.00</valor></totalImpuesto>"
            + "</totalConImpuestos><propina>0.00</propina><importeTotal>5.00</importeTotal><moneda>DOLAR</moneda>"
            + "<pagos><pago><formaPago>01</formaPago><total>4.00</total></pago><pago><formaPago>19</formaPago><total>1.00</total></pago></pagos></infoFactura>"
            + "<detalles><detalle><codigoPrincipal>P1</codigoPrincipal><descripcion>Cono &amp; helado</descripcion><cantidad>2</cantidad>"
            + "<precioUnitario>1.304348</precioUnitario><descuento>0.00</descuento><precioTotalSinImpuesto>2.61</precioTotalSinImpuesto></detalle></detalles>"
            + "<infoAdicional><campoAdicional nombre=\"Email\">cliente@correo.com</campoAdicional></infoAdicional></factura>";

    @Test
    void leeElEmisorElNumeroYElComprador() {
        var r = RideFactura.desde(XML);
        assertThat(r.getRazonSocial()).isEqualTo("La Choza & Cía");
        assertThat(r.getRuc()).isEqualTo("1105750077001");
        assertThat(r.getNumero()).isEqualTo("001-001-000000007");
        assertThat(r.getAmbiente()).isEqualTo("PRUEBAS");
        assertThat(r.getContribuyenteRimpe()).isEqualTo("CONTRIBUYENTE RÉGIMEN RIMPE");
        assertThat(r.getClaveAcceso()).hasSize(49);
        assertThat(r.getRazonSocialComprador()).isEqualTo("CONSUMIDOR FINAL");
        assertThat(r.getIdentificacionComprador()).isEqualTo("9999999999999");
    }

    @Test
    void leeDetallesTotalesYFormasDePago() {
        var r = RideFactura.desde(XML);
        assertThat(r.getDetalles()).hasSize(1);
        assertThat(r.getDetalles().get(0).getDescripcion()).isEqualTo("Cono & helado");
        assertThat(r.getDetalles().get(0).getTotal()).isEqualTo("2.61");
        assertThat(r.getSubtotales()).extracting(RideFactura.Par::getEtiqueta).containsExactly("SUBTOTAL 15%", "SUBTOTAL 0%");
        assertThat(r.getImpuestos().get(0).getValor()).isEqualTo("0.52");
        assertThat(r.getImporteTotal()).isEqualTo("5.00");
        assertThat(r.getPagos()).extracting(RideFactura.Par::getEtiqueta)
                .containsExactly("SIN UTILIZACIÓN DEL SISTEMA FINANCIERO", "TARJETA DE CRÉDITO");
        assertThat(r.getAdicional().get(0).getValor()).isEqualTo("cliente@correo.com");
    }

    @Test
    void unXmlInvalidoDaUnErrorClaro() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> RideFactura.desde("no es xml"))
                .isInstanceOf(IllegalStateException.class);
    }
}
