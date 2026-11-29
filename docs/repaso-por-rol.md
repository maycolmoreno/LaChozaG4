# Repaso por rol

Lista de comprobación para validar el sistema con un usuario de cada rol. Cada rol tiene su propia
pantalla de inicio y un menú distinto; si algo de esta lista falla, es un error de permisos o de menú.

Las reglas de acceso se verifican automáticamente (`SeguridadPorRolTest` en la API y en la web); esta guía
cubre lo que solo se ve en pantalla.

## La diferencia entre camarero y cajero

Los dos **toman pedidos** (crear, enviar a cocina y barra, entregar). La diferencia es el dinero:

- **Camarero:** crea pedidos y los entrega, pero **no cobra**. No ve *Cuentas* ni *Caja* ni el botón de cobro.
- **Cajero:** crea pedidos **y cobra**; además maneja la caja.

## Antes de empezar

- La API (puerto 8081) y la web (puerto 8085) están arriba.
- Hay un usuario por rol: `camarero`, `cajero`, `cocina`, `bar` y el admin.
- Hay datos base: un comedor con mesas, "Seco" en una categoría de platos y una bebida en la categoría **BAR**.
- El cajero tiene la caja **abierta** (la caja es obligatoria para crear pedidos y cobrar).

## Camarero  (entra en *Pedidos*)

| Comprueba | Resultado esperado |
|---|---|
| Menú lateral | Solo *Mesas y pedidos* y *Pedidos*. No aparece *Cuentas*, *Caja* ni *Configuración*. |
| Mapa de mesas | Las mesas aparecen **agrupadas por comedor** (no bajo "Sin asignar"). |
| Crear un pedido mixto (plato + bebida) | Un solo pedido, enviado a cocina y barra con un clic. |
| Cliente | Sin elegir cliente, usa "Consumidor final". |
| Cancelar un pedido pendiente propio | Pide un motivo. |
| Cancelar el pedido de otro camarero | La API lo rechaza. |
| Pedido listo | Aviso azul con el botón **Entregar todo**. |
| Botón de cobro en el mapa | **No** aparece. |
| Indicador de ventas del día | **No** aparece (solo el admin). |

## Cajero  (entra en *Cuentas*)

| Comprueba | Resultado esperado |
|---|---|
| Menú lateral | *Mesas y cobro*, *Pedidos*, *Cuentas*, *Caja*. |
| Crear pedidos | Igual que el camarero (necesita la caja abierta). |
| Caja | Puede abrirla y cerrarla; el cierre espera pagos **más propinas**. |
| Cuentas | Abre en **Cuentas por cobrar** con un botón *Cobrar* por fila. |
| Cobro | Por monto, en partes iguales (2 a 5) o por productos; con propina opcional. |
| Mapa de mesas | Las mesas aparecen agrupadas por comedor y las ocupadas tienen el botón verde de cobro. |
| Anular un pago | Solo dentro del turno de caja abierto, con motivo. |
| Reportes / Productos / Usuarios | Acceso denegado. |

## Cocina  (entra en *Kitchen Display*)

| Comprueba | Resultado esperado |
|---|---|
| Menú lateral | Solo *Órdenes Cocina*. |
| Pantalla | Ve **solo los platos**; no ve bebidas ni entradas de piscina. |
| Botón *Listo* | Marca solo su parte; en un pedido mixto el pedido sigue en la barra hasta que ella termine. |
| Mensaje de error | Si el cambio falla, se muestra en rojo (no "listo" en falso). |

## Bar  (entra en *Bar Display*)

| Comprueba | Resultado esperado |
|---|---|
| Menú lateral | Solo *Órdenes Bar*. |
| Pantalla | Ve **solo las bebidas** (categoría BAR) y la lista **no sale vacía**. |
| Botón *Listo* | Marca solo su parte. |
| Cuando cocina y barra terminan | El pedido pasa a *Por entregar* y el camarero recibe el aviso. |

## Admin

| Comprueba | Resultado esperado |
|---|---|
| Menú | *Operación*, *Cocina & Bar*, *Reportes* y *Configuración* (Productos, Categorías, Clientes, Mesas, Comedores, Usuarios). |
| Productos de piscina | "Controla inventario" desmarcado; aparecen como *Servicio* y nunca como agotados. |
| Reporte del día | Ventas, productos y **propinas aparte**. |

## Flujo completo (con los cuatro roles)

1. **Camarero:** crea en una mesa un pedido con plato + bebida.
2. **Cocina** y **Bar:** cada uno marca *Listo* su parte.
3. **Camarero:** pulsa *Entregar todo*.
4. **Cajero:** cobra desde el mapa o desde *Cuentas* (probar propina y división por productos).
5. La mesa queda **libre** al cobrar con todo entregado.

## Dónde se definen los permisos

- API: `SeguridadConfig` (reglas por URL) y las anotaciones `@PreAuthorize` de cada controlador.
- Web: `SecurityConfig` y el menú en `Masterplantilla/Master.html`.
- Si se añade una pantalla nueva para un rol, hay que darle ese rol en **ambos** proyectos y en la
  prueba `SeguridadPorRolTest`.
