# Configuración y claves

Las claves **no se guardan en el repositorio**. Cada equipo tiene las suyas.

## Armar un equipo nuevo (API `pisip`)

1. Copia `pisip/src/main/resources/application-dev.properties.example` como
   `pisip/src/main/resources/application-dev.properties` (este archivo está en `.gitignore`, no se sube a Git).
2. Llena los valores:
   - `spring.datasource.password`: la clave de PostgreSQL de ese equipo.
   - `jwt.secret`: una cadena larga y aleatoria. Para generarla:
     `python -c "import secrets,base64;print(base64.b64encode(secrets.token_bytes(64)).decode())"`
   - `dropbox.*`: opcional. Sin Dropbox el sistema funciona igual; solo no se guardan los comprobantes de
     transferencia en Dropbox.
3. En un servidor se pueden dar los mismos valores como variables de entorno en lugar del archivo:
   `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `DROPBOX_APP_KEY`, `DROPBOX_APP_SECRET`, `DROPBOX_REFRESH_TOKEN`.

## Lo que se configura desde el sistema (no hace falta tocar archivos)

- **Firma electrónica (.p12) y correo (SMTP):** menú *Firma y correo* (solo administrador). Se guardan en la base de
  datos con las claves cifradas.
- **Datos del negocio y del emisor (RUC, razón social, ambiente pruebas/producción):** menú *Mi negocio*.

La llave maestra que cifra esas claves vive en `~/.lachoza/clave-maestra.key` (en Windows:
`C:\Users\<usuario>\.lachoza\`). **Respáldala junto con la base de datos.** Sin ella hay que volver a cargar la firma y
la clave del correo.

## Rotar una clave (si se expuso o por higiene)

| Clave | Cómo cambiarla |
|---|---|
| Sesiones (`jwt.secret`) | Poner otro valor en `application-dev.properties` y reiniciar el API. Cierra todas las sesiones. |
| Base de datos | En PostgreSQL: `ALTER USER postgres PASSWORD 'nueva';` y poner la misma en `application-dev.properties`. |
| Dropbox | Consola de Dropbox (dropbox.com/developers/apps): regenerar el secreto de la app o crear una app nueva, autorizarla de nuevo para obtener otro *refresh token*, y revocar el acceso anterior. |
| Contraseña de aplicación de Gmail | Crear otra en la cuenta de Google, pegarla en *Firma y correo* y revocar la anterior. |

Cambiar una clave en el código o en un archivo **no borra la anterior del historial de Git**: por eso se rota, no solo
se quita.
