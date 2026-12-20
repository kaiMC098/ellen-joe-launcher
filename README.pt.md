<div align="center">
<img src="app/src/main/res/drawable/nux_icon.png" alt="Logo do Ellen Joe Launcher" width="112" height="112">

# Ellen Joe Launcher

Um launcher de **Minecraft: Java Edition** para Android com interface escura em vidro inspirada em Ellen Joe (*Zenless Zone Zero*).

[![Download](https://img.shields.io/github/v/release/kaiMC098/ellen-joe-launcher?label=APK&color=e04f5f)](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
[![GPL-3.0](https://img.shields.io/badge/Licen%C3%A7a-GPL--3.0-blue.svg)](LICENSE)

</div>

> **Versão modificada não oficial.** Não é afiliada à Mojang Studios, Microsoft ou HoYoverse.

## Sobre

Baseado no AmberLauncher, NUX Launcher, Zalith Launcher 2 e PojavLauncher. Inclui Java 8/17/21/25, renderizadores móveis, instâncias isoladas e instalação de mods, shaders, resource packs e modpacks do Modrinth e CurseForge.

## Recursos

- **Instâncias separadas**, cada uma com versão, loader, mods e configurações próprias.
- **Cada modpack ganha uma instância nova**: nome, versão do Minecraft, loader, versão do loader e lista de mods são lidos de `.mrpack`/`.zip`; a instância selecionada nunca é sobrescrita. Downloads paralelos limitados, retry com backoff, verificação de hash e arquivos `.part`; falhas são informadas, nunca escondidas.
- **Vanilla, Fabric (incl. Legacy Fabric), Forge, NeoForge e Quilt**.
- **Tela Mods**: busca no Modrinth/CurseForge, dependências, importação local e diálogo com progresso e cancelamento.
- **Papel de parede**: foto, GIF/MP4 com poster de fallback, ligar/desligar, som e pausa automática em segundo plano ou com economia de bateria.
- **Controles touch** editáveis, macros, giroscópio, gamepad e teclado físico.
- **Desempenho**: perfis Bateria/Equilibrado/Desempenho, analisador de crash e gravador de tela.
- **Idiomas**: vietnamita (padrão), inglês, espanhol, filipino, português, tailandês, chinês e indonésio.

## Capturas

![Início](docs/screenshots/home-v2.jpg)
![Mods](docs/screenshots/mods.jpg)
![Sobre](docs/screenshots/about.jpg)

## Download e instalação

1. Abra [Releases](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest).
2. Baixe `EllenJoeLauncher-release.apk` (recomendado) ou `EllenJoeLauncher-debug.apk`.
3. Instale no Android 8.0+ (API 26), `arm64-v8a`; recomendam-se 4 GB de RAM e alguns GB livres.
4. Atualizações pela própria app (**Configurações → Atualizações**), mantendo a mesma assinatura.

## Requisitos e build

Celular: Android 8.0+, arm64-v8a, 4 GB de RAM e 3–5 GB livres.
Build: JDK 17+, Android SDK Platform 37 + Build Tools 36+ e Internet para o primeiro download.

```bash
git clone https://github.com/kaiMC098/ellen-joe-launcher.git
cd ellen-joe-launcher
# Crie local.properties (não commite): sdk.dir=/caminho/para/Android/Sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

O GitHub Actions gera os APKs como artefatos.

## Uso

1. Adicione uma conta (**Microsoft**, **Ely.by** ou offline) na aba Contas.
2. Na Início crie uma instância ou use o fluxo de modpack a partir de `.mrpack`/`.zip`.
3. Toque em **BAIXAR**, aguarde e toque em **JOGAR**. Uma instância incompleta não pode ser iniciada.
4. Instale mods na aba Mods; instalar um modpack também cria uma instância nova.
5. Personalize papel de parede, tema, controles e desempenho em Configurações.

## Relatar erros

Abra uma issue com modelo, versão do Android, versão do launcher, instância/loader/Minecraft e um log exportado pelo analisador de crash (sem tokens ou chaves).

## Idiomas

[Tiếng Việt](README.md) · [English](README.en.md) · [Español](README.es.md) · [Filipino](README.fil.md) · [Português](README.pt.md) · [ภาษาไทย](README.th.md) · [中文](README.zh.md)

## Créditos e licença

Baseado em [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher), [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs), [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2), [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) e [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher). Créditos completos em [NOTICE.md](NOTICE.md). Licença [GNU GPL v3.0](LICENSE).
