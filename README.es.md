<div align="center">
<img src="app/src/main/res/drawable/nux_icon.png" alt="Logo de Ellen Joe Launcher" width="112" height="112">

# Ellen Joe Launcher

Un lanzador de **Minecraft: Java Edition** para Android con interfaz oscura de cristal inspirada en Ellen Joe (*Zenless Zone Zero*).

[![Descargas](https://img.shields.io/github/v/release/kaiMC098/ellen-joe-launcher?label=APK&color=e04f5f)](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
[![GPL-3.0](https://img.shields.io/badge/Licencia-GPL--3.0-blue.svg)](LICENSE)

</div>

> **Versión modificada no oficial.** No está afiliada a Mojang Studios, Microsoft ni HoYoverse.

## Acerca del proyecto

Basado en AmberLauncher, NUX Launcher, Zalith Launcher 2 y PojavLauncher. Incluye Java 8/17/21/25 y renderizadores móviles, admite instancias aisladas e instala mods, shaders, paquetes de recursos y modpacks desde Modrinth y CurseForge.

## Funciones reales

- **Instancias independientes** con versión, loader, mods y ajustes propios.
- **Los modpacks crean su propia instancia**: se leen nombre, versión de Minecraft, loader, versión del loader y lista de mods desde `.mrpack`/`.zip`; nunca se sobrescribe la instancia seleccionada. Descarga paralela limitada, reintentos con retroceso, verificación de hash y archivos `.part`; un archivo fallido se informa, no se oculta.
- **Vanilla, Fabric (incl. Legacy Fabric), Forge, NeoForge y Quilt**.
- **Pantalla Mods**: búsqueda en Modrinth/CurseForge, dependencias, importación local y diálogo con progreso y cancelación.
- **Fondo personalizable**: imágenes, GIF/MP4 animados con póster de respaldo, interruptor, sonido y pausa automática en segundo plano o con ahorro de energía.
- **Controles táctiles** editables, macros, giroscopio, gamepad y teclado físico.
- **Rendimiento**: perfiles de batería/equilibrado/rendimiento, analysador de crashes y grabador de pantalla.
- **Idiomas**: vietnamita (predeterminado), inglés, español, filipino, portugués, tailandés, chino simplificado e indonesio.

## Capturas

![Inicio](docs/screenshots/home-v2.jpg)
![Mods](docs/screenshots/mods.jpg)
![Acerca de](docs/screenshots/about.jpg)

## Descarga e instalación

1. Abre [Releases](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest).
2. Descarga `EllenJoeLauncher-release.apk` (recomendado) o `EllenJoeLauncher-debug.apk`.
3. Instala en Android 8.0+ (API 26), `arm64-v8a`; se recomiendan 4 GB de RAM y varios GB libres.
4. Las actualizaciones se instalan desde la app (**Ajustes → Actualizaciones**) con la misma firma.

## Requisitos y compilación

Teléfono: Android 8.0+, arm64-v8a, 4 GB de RAM recomendados y 3–5 GB libres.
Compilación: JDK 17+, Android SDK Platform 37 + Build Tools 36+ e Internet para la primera descarga de dependencias.

```bash
git clone https://github.com/kaiMC098/ellen-joe-launcher.git
cd ellen-joe-launcher
# Crea local.properties (no lo subas) con: sdk.dir=/ruta/al/Android/Sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

GitHub Actions genera los APK y los adjunta como artefactos. Los lanzamientos oficiales usan una clave privada en Secrets.

## Uso

1. Añade una cuenta (**Microsoft**, **Ely.by** u **offline**) en la pestaña Cuentas.
2. En Inicio crea una instancia o usa el flujo de modpack para crear una desde `.mrpack`/`.zip`.
3. Pulsa **DESCARGAR**, espera y pulsa **JUGAR**. Una instalación incompleta no se puede iniciar.
4. Instala mods desde la pestaña Mods; instalar un modpack aquí también crea una instancia nueva.
5. Personaliza fondo, tema, controles y rendimiento en Ajustes.

## Informar de errores

Abre un issue e incluye modelo, versión de Android, versión del lanzador, instancia/loader/Minecraft y un log exportado desde el analizador de crashes (sin tokens ni claves).

## Idiomas

[Tiếng Việt](README.md) · [English](README.en.md) · [Español](README.es.md) · [Filipino](README.fil.md) · [Português](README.pt.md) · [ภาษาไทย](README.th.md) · [中文](README.zh.md)

## Créditos y licencia

Basado en [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher), [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs), [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2), [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) y [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher). Concesiones completas en [NOTICE.md](NOTICE.md). Licencia [GNU GPL v3.0](LICENSE).
