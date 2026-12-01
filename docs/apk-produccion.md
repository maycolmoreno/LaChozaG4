# APK de producción (app del celular)

## Generar la APK firmada

Desde la carpeta `ChozaMaui`, en PowerShell:

    .\publicar-apk.ps1

Deja `Choza POS.apk` en el Escritorio. Para una actualización, sube el número de versión **cada vez**:

    .\publicar-apk.ps1 -Codigo 2 -Version 1.0.1

## La llave de firma (¡guárdala!)

La APK se firma con `C:\Users\<usuario>\.lachoza\apk\lachoza-release.keystore`, y sus claves están en
`firma.env` en esa misma carpeta. **No se versionan.**

- **Haz una copia de esos dos archivos en un lugar seguro** (memoria USB o gestor de contraseñas).
- Android solo permite **actualizar** una app instalada si la nueva APK está firmada con la misma llave. Si la pierdes,
  hay que desinstalar la app de cada celular e instalar de nuevo (no se pierden los datos del servidor).

## Instalar en un celular

1. Si el celular ya tiene una versión anterior (de prueba o distinta), **desinstálala primero**: la firma es distinta.
2. Copia `Choza POS.apk` al celular e instálala (permitir "orígenes desconocidos" para el instalador que uses).
3. Al abrir la app, escribe la IP del servidor (el computador del local, por ejemplo `192.168.0.151`) y el puerto 8081.
