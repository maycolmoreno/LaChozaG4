# Lista de verificación para pasar a producción

Marca cada punto antes del primer día de operación real.

## 1. Seguridad
- [ ] Cambiada la **clave de PostgreSQL** (distinta a la del usuario `admin` del sistema).
- [ ] Cambiada la clave del usuario **admin** del sistema.
- [ ] Renovada o eliminada la aplicación de **Dropbox** (las claves anteriores estuvieron en Git).
- [ ] El repositorio de GitHub es **privado**.
- [ ] Hecha una copia de respaldo de `~/.lachoza/clave-maestra.key` y de `~/.lachoza/apk/` (llave de la APK).

## 2. Datos del negocio (menú *Mi negocio*)
- [ ] RUC, razón social y dirección de la matriz correctos (los de quien es la firma electrónica).
- [ ] Establecimiento y punto de emisión (normalmente 001-001).
- [ ] Confirmado con el contador qué documento corresponde emitir (RIMPE **Negocio Popular** emite notas de venta;
      **Emprendedor** emite facturas) y si los productos llevan IVA.
- [ ] Cada producto tiene su **IVA** correcto (15 % por defecto; 0 % si no lo lleva).

## 3. Facturación electrónica (menú *Firma y correo*)
- [ ] Firma electrónica (.p12) cargada y **vigente**.
- [ ] Correo configurado y probado con **Enviar prueba**.
- [ ] Probadas en **Pruebas**: una factura, una factura con cédula y una nota de crédito, todas *autorizadas*.
- [ ] Cambiado el ambiente a **Producción** en *Mi negocio* (solo cuando todo lo anterior esté listo).
- [ ] La primera factura real se revisa en el SRI en línea.

## 4. Operación
- [ ] Usuarios creados para cada persona (admin, cajero, camareros, cocina, barra) con claves propias.
- [ ] Productos, categorías, mesas y comedores cargados.
- [ ] El computador del local con **IP fija** (la app del celular apunta a esa IP) y el API y la web iniciándose solos.
- [ ] **Copia de seguridad diaria** de la base de datos PostgreSQL.

## 5. App del celular
- [ ] APK de producción instalada en cada celular (ver `apk-produccion.md`) y la IP del servidor escrita.
- [ ] Probado en un celular: iniciar sesión, abrir caja, tomar un pedido, cobrar y cerrar.
