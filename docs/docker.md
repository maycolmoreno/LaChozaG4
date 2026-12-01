# La Choza con Docker

Con Docker el sistema completo (base de datos + API + web) se instala **con un solo comando** y después **arranca solo**
junto con Windows. No hace falta instalar Java, Maven ni PostgreSQL, ni abrir ventanas de comandos cada día.

## Requisitos del computador del local

- Windows 10/11 con **Docker Desktop** instalado.
- En Docker Desktop → Configuración → General: activar **"Start Docker Desktop when you sign in"**
  (y que el usuario inicie sesión solo al encender, si quieres que arranque sin intervención).
- **IP fija** para ese computador (en el router o en Windows): la app del celular apunta a esa IP.

## Primera instalación

1. Copia la carpeta del proyecto al computador.
2. Copia `.env.example` como `.env` y llena `DB_PASSWORD` y `JWT_SECRET` (las instrucciones están dentro del archivo).
3. En una terminal, dentro de la carpeta del proyecto:

        docker compose up -d --build

   La primera vez tarda unos minutos (descarga y compila). Las siguientes veces es inmediato.
4. Abre `http://localhost:8085`. En la primera vez el sistema te pide **crear el usuario administrador**.
5. Entra y completa **Mi negocio** y **Firma y correo** (ver `checklist-produccion.md`).
6. En el celular: instala la APK, y escribe la IP del computador y el puerto **8081**.

> Windows pedirá permitir el acceso por el cortafuegos la primera vez: acepta **redes privadas** para que los
> celulares del local puedan conectarse.

## Uso diario

- **No hay que hacer nada**: los servicios tienen `restart: unless-stopped`, así que Docker los levanta solos al
  encender el computador.
- Ver si están bien:  `docker compose ps` (los tres deben decir *healthy*).
- Ver los registros si algo falla:  `docker compose logs -f api`
- Detener:  `docker compose stop`   ·   Iniciar:  `docker compose start`

## Actualizar a una versión nueva

    git pull
    docker compose up -d --build

Los datos **no se pierden**: viven en volúmenes de Docker (`pgdata` y `llaves`), no en las imágenes.

## Respaldos (¡importante!)

    .\docker\respaldo.ps1

Guarda la base de datos y la llave maestra en `C:\LaChoza\respaldos\<fecha>`. Prográmalo cada día con el
**Programador de tareas** de Windows y copia esa carpeta a una memoria USB o a la nube de vez en cuando.

Para volver a un respaldo:  `.\docker\restaurar.ps1 -Carpeta "C:\LaChoza\respaldos\2026-11-30_08-00"`

> **Sin la llave maestra** (`clave-maestra.key`) no se pueden leer la firma electrónica ni la clave del correo
> guardadas: habría que volver a cargarlas. Por eso el respaldo la incluye.

## Cosas que conviene saber

- **La base de datos no se expone** fuera de Docker: solo el API puede hablar con ella.
- **Hora de Ecuador:** los contenedores usan `America/Guayaquil`. Es necesario para que la fecha de las facturas
  electrónicas sea la correcta.
- **Migrar datos desde otra instalación** (por ejemplo la de pruebas): haz un respaldo allí con `pg_dump -Fc` y
  restáuralo con `restaurar.ps1`.
- **Cambiar la clave de la base de datos** después de instalada: no basta con editar `.env`; hay que cambiarla también
  dentro de PostgreSQL (`docker exec -it lachoza-db psql -U lachoza -c "ALTER USER lachoza PASSWORD 'nueva';"`).
