<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.webp" width="192" align="left" style="margin-right:16px;"/>

**A minimalist, terminal-inspired music player**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![Android](https://img.shields.io/badge/Platform-Android%207.0%2B-green.svg)](https://www.android.com)
[![Desktop](https://img.shields.io/badge/Platform-Linux%20%7C%20Windows%20%7C%20macOS-blue.svg)](https://github.com/josemri/plyr/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-purple.svg)](https://kotlinlang.org)

Stream any song, build playlists, share them with a QR code, sync across devices. Terminal-inspired, runs on Android, Windows, Linux and macOS. Open source, no ads, no telemetry. Features: YouTube streaming, local playlists, offline downloads, QR share, cross-device sync, desktop integration.

## android

<div align="center">
  <img src="screenshots/home_screen.jpeg" width="270" />
  <img src="screenshots/playlist_screen.jpeg" width="270" />
  <img src="screenshots/search_screen.jpeg" width="270" />
</div>

## desktop

<div align="center">
  <img src="screenshots/home_screen_desktop.jpeg" width="270" />
  <img src="screenshots/playlist_screen_desktop.jpeg" width="270" />
  <img src="screenshots/search_screen_desktop.jpeg" width="270" />
</div>

## roadmap

- [ ] **Web port** — browser client (proposal in `okf/proposals/web-port.md`).
- [x] **Android Auto** — library and playback shipped in v1.7.0. Pending: validation in a real car or Desktop Head Unit (only tested on a phone so far).
- [x] **Architecture: `MusicService` owns the player** — the service creates and holds the shared `ExoPlayer`.
- [ ] **Architecture: `PlayerViewModel` orchestration** — still ~1000 lines; plan in `okf/proposals/player-viewmodel-orchestrator.md`.
- [ ] **Tests** — run instrumented tests on a device: QrCode, DataImporter. No emulator job in CI yet.
- [ ] **Flaky test** — `PlaylistsScreenTest.laRejillaMuestraLasListasYElBotonDeVolver` failed once in CI with `UncaughtExceptionsBeforeTest` (an uncaught coroutine exception leaked from another test in the same JVM). It passed on rerun and locally; the source is not yet identified.
- [x] **Release safety** — the automatic CI gate in `auto-release.yml` is back (waits for CI of the released commit; skips `[skip ci]` release bumps).
- [x] **Release assets** — solo 5 ficheros por release: `plyr.apk`, `.AppImage`, `.msi`, `.dmg` (Apple Silicon) y `sha256SUM.txt` con los cuatro hashes. Sin `.deb`, `.rpm`, `.dmg` de Intel ni `.sha256` por plataforma (implementado en `ci/restore-ci-gate`).
- [x] **Release notes** — título `vX.X.X` y cuerpo = listado de commits + `**SHA-256:**` del APK. Sin sección Installation, tamaño del APK ni contador de commits (implementado en `ci/restore-ci-gate`).
- [x] **CI: limpiar runners sin publicación** — retirados `macos-15-intel`, `packageDeb`/`packageRpm` y los formatos `Deb`/`Rpm` de `desktop/build.gradle.kts`; `run.sh` ya no ofrece `deb`/`rpm` (implementado en `ci/restore-ci-gate`).
- [x] **Security** — dependency graph and review in CI (`dependencies` job).
- [x] **Backup** — `allowBackup="true"` is intentional: Auto Backup includes the database and covers and excludes device-bound config (`backup_rules.xml`, `data_extraction_rules.xml`).
- [x] **Build hygiene** — compiler warnings removed, Gradle/AGP/Kotlin migrated.
- [x] **Desktop search: espacio no debe pausar** — con el text input seleccionado, pulsar espacio debe escribir en el buscador y no registrar el atajo de reproducción ni parar la canción (`consumeTextInputKeys` en los dos buscadores; paridad con el atajo global).
- [x] **Desktop: adelantar canción se queda cargando** — `<<`/`>>` siguen activos durante la carga porque `PlayerController`/`PlayerViewModel` encadenan saltos con `PendingSkips`; mismo cambio en Android por paridad.
- [x] **fix search** — los resultados de canciones salen en un `LazyColumn` vertical normal, sin scroll lateral (`fix/desktop-search-and-playback`).
- [x] **rm close** — retirado el botón `← close` de la pantalla de búsqueda; el inicio sigue accesible desde el botón-logo del panel lateral.
- [x] **rm plyr_search bttn** — retirado el botón `[ Search ]`; la búsqueda se lanza con Intro.
- [x] **carrusel desktop** — botones `<`/`>` para mover el carrusel de listas de YouTube en la búsqueda de escritorio.
- [ ] **limite playlist** — eliminar limite de resultados por playlist

## license

[![GNU GPLv3](https://www.gnu.org/graphics/gplv3-127x51.png)](https://www.gnu.org/licenses/gpl-3.0.en.html)

**_plyr** is Free Software: You can use, study, share, and improve it at will. Specifically you can redistribute and/or modify it under the terms of the [GNU General Public License](https://www.gnu.org/licenses/gpl-3.0.en.html) as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This project uses:

- [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor), originally created by [Team NewPipe](https://github.com/TeamNewPipe), licensed under GPL-3.0.
- [ExoPlayer / Media3](https://developer.android.com/media/media3), [Room](https://developer.android.com/jetpack/androidx/releases/room), [Compose](https://developer.android.com/jetpack/compose), [OkHttp](https://square.github.io/okhttp/), [Coil](https://coil-kt.github.io/coil/) and [CameraX](https://developer.android.com/training/camerax), each under their respective licenses.

---

<div align="center">
  <b>Made with ♫ by <a href="https://github.com/josemri">josemri</a></b>
</div>
