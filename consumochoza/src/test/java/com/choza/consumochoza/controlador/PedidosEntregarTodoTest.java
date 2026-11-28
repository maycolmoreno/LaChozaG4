package com.choza.consumochoza.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.choza.consumochoza.modelo.dto.MesaDTO;
import com.choza.consumochoza.modelo.dto.PedidoDTO;
import com.choza.consumochoza.service.ICategoriaService;
import com.choza.consumochoza.service.IClienteService;
import com.choza.consumochoza.service.IComedorService;
import com.choza.consumochoza.service.ICuentaService;
import com.choza.consumochoza.service.IMesaService;
import com.choza.consumochoza.service.IPagoService;
import com.choza.consumochoza.service.IPedidoService;
import com.choza.consumochoza.service.IProductoService;
import com.choza.consumochoza.service.IUsuarioService;

/** "Entregar todo": entrega en un toque los pedidos listos, de una mesa o de todas. */
@ExtendWith(MockitoExtension.class)
class PedidosEntregarTodoTest {

    @Mock private IPedidoService pedidoService;
    @Mock private IUsuarioService usuarioService;
    @Mock private IMesaService mesaService;
    @Mock private IClienteService clienteService;
    @Mock private IProductoService productoService;
    @Mock private ICategoriaService categoriaService;
    @Mock private ICuentaService cuentaService;
    @Mock private IPagoService pagoService;
    @Mock private IComedorService comedorService;

    @InjectMocks private PedidosControlador controlador;

    private static PedidoDTO pedido(int id, int idMesa, String estado) {
        PedidoDTO p = new PedidoDTO();
        p.setIdpedido(id);
        p.setEstado(estado);
        MesaDTO mesa = new MesaDTO();
        mesa.setIdmesa(idMesa);
        p.setMesa(mesa);
        return p;
    }

    @Test
    void sinMesaEntregaTodosLosPedidosListos() {
        when(pedidoService.listarTodos()).thenReturn(List.of(
                pedido(1, 2, "LISTO_PARA_ENTREGA"), pedido(2, 3, "LISTO_PARA_ENTREGA"), pedido(3, 2, "EN_COCINA")));
        var flash = new RedirectAttributesModelMap();

        controlador.entregarTodo(null, flash);

        verify(pedidoService).cambiarEstado(1, "COMPLETADO");
        verify(pedidoService).cambiarEstado(2, "COMPLETADO");
        verify(pedidoService, never()).cambiarEstado(eq(3), anyString()); // aun esta en cocina
        assertThat(flash.getFlashAttributes().get("mensajeExito")).isEqualTo("2 pedidos entregados.");
    }

    @Test
    void conMesaSoloEntregaLosDeEsaMesa() {
        when(pedidoService.listarTodos()).thenReturn(List.of(
                pedido(1, 2, "LISTO_PARA_ENTREGA"), pedido(2, 3, "LISTO_PARA_ENTREGA")));
        var flash = new RedirectAttributesModelMap();

        controlador.entregarTodo(2, flash);

        verify(pedidoService).cambiarEstado(1, "COMPLETADO");
        verify(pedidoService, never()).cambiarEstado(eq(2), anyString());
        assertThat(flash.getFlashAttributes().get("mensajeExito")).isEqualTo("1 pedido entregado.");
    }

    @Test
    void unFalloNoImpideEntregarLosDemasYSeInforma() {
        when(pedidoService.listarTodos()).thenReturn(List.of(
                pedido(1, 2, "LISTO_PARA_ENTREGA"), pedido(2, 2, "LISTO_PARA_ENTREGA")));
        doThrow(new RuntimeException("cuenta anulada")).when(pedidoService).cambiarEstado(eq(1), anyString());
        var flash = new RedirectAttributesModelMap();

        controlador.entregarTodo(null, flash);

        verify(pedidoService).cambiarEstado(2, "COMPLETADO");
        assertThat(flash.getFlashAttributes().get("mensajeExito")).isEqualTo("1 pedido entregado.");
        assertThat(flash.getFlashAttributes().get("mensajeError").toString()).contains("#1").contains("cuenta anulada");
    }

    @Test
    void sinPedidosListosAvisa() {
        when(pedidoService.listarTodos()).thenReturn(List.of(pedido(1, 2, "EN_COCINA")));
        var flash = new RedirectAttributesModelMap();

        controlador.entregarTodo(null, flash);

        verify(pedidoService, never()).cambiarEstado(anyInt(), anyString());
        assertThat(flash.getFlashAttributes().get("mensajeError")).isEqualTo("No hay pedidos listos para entregar.");
    }
}
