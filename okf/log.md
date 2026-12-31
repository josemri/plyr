# Registro de cambios del bundle

## 2026-12-29

* **Simplificado**: `auto-release.yml` publica exactamente 5 assets por release
  (`plyr.apk`, `.AppImage`, `.msi`, `.dmg` de Apple Silicon y `sha256SUM.txt` con
  los cuatro hashes), en lugar de `.deb`/`.rpm`, dos `.dmg` y un `.sha256` por
  plataforma. La matriz `desktop` baja a 3 runners y macOS deja de ser
  no-bloqueante.
* **Simplificado**: el cuerpo de la release versionada y de `latest` es solo el
  listado de commits (`- asunto (hash)`) y `**SHA-256:** \`<hash del APK>\``;
  se eliminan la sección Installation, el tamaño del APK y el contador de commits.
* **Actualizado**: `desktop/build.gradle.kts` declara solo `AppImage`, `Msi` y
  `Dmg`; se retiran `patch-deb.sh` y `io.github.josemri.plyr.metainfo.xml`, y
  `run.sh` ya no ofrece `deb`/`rpm`. Los cambios aplican a partir de la próxima
  release, sin editar las ya publicadas.
* **Actualizado**: `systems/ci-and-release.md`, `systems/desktop-app.md`,
  `systems/build-and-env.md`, `systems/release-on-merge.md` y
  `playbooks/release.md`.
* **Corregido**: fallo del runner macOS en el primer auto-release tras la
  simplificación. Gradle 9 rechazaba `packageDmg` por dependencia implícita con
  `packageAppImage` (ambos comparten `compose/binaries/main/app`) al usar
  `packageDistributionForCurrentOS`. Ahora cada runner compila solo su formato
  (`packageAppImage`/`packageMsi`/`packageDmg`) y `desktop/build.gradle.kts`
  declara el orden entre tareas de jpackage. En el relanzamiento, el job de macOS
  falló antes de arrancar por falta de capacidad de runners arm64 (sin logs de
  Gradle), así que se reintentó el job fallido.
* **Corregido**: UI de búsqueda y controles de escritorio. Los campos de texto
  consumen espacio y flechas antes del atajo global (`KeyboardShortcuts`), los
  resultados de canciones pasan a un `LazyColumn` vertical sin paquetes ni scroll
  lateral, el carrusel de listas de YouTube añade botones `<`/`>`, y se retiran
  `← close` y `[ Search ]` (la búsqueda se lanza con Intro). `<<`/`>>` siguen
  activos durante la carga porque el controlador encadena saltos con
  `PendingSkips`; mismo cambio en Android por paridad.
* **Corregido**: `sed -i -E` no subía la versión en el runner macOS (BSD sed
  interpreta `-E` como sufijo de backup), así que v1.7.2 publicó un
  `plyr-1.7.1.dmg` con la versión anterior. Los tres bumps del auto-release usan
  ahora `perl -pi -e` y verifican `versionCode`/`versionName`; `publish` rechaza
  instalables cuyo nombre no lleve la versión publicada.

## 2026-12-02

* **Incidente**: v1.6.5 y v1.6.6 cerraban la app al empezar a reproducir. Causa:
  `PlyrMediaLibraryService` (Android Auto, `b1a8a61`) creaba una segunda
  `MediaLibrarySession` sobre el mismo `ExoPlayer` sin `setId`. Media3 lanza
  `IllegalStateException("Session ID must be unique")`. Ver
  `constraints/release-safety.md`.
* **Añadido**: `constraints/release-safety.md` y `playbooks/playback-smoke.md`.
* **Restaurado**: job `ci-gate` en `auto-release.yml`, con consulta sin filtros y
  salto de commits `[skip ci]`. Se retiró temporalmente en PR #31. Antes,
  **implementado y retirado**: job `ci-gate` en `auto-release.yml` (PR #29). No
  encontraba el run de CI del commit publicado y bloqueó releases; se retiró
  temporalmente en PR #31. Hasta que vuelva, CI verde se comprueba a mano.
* **Publicado**: v1.7.0 (`minor`), que incluye el arreglo del cierre en
  reproducción (PR #29).
* **Actualizado**: `systems/android-app.md` (sesiones y ID de `MusicService` y de
  la biblioteca), `constraints/verification.md` (lo que la matriz no cubre) y
  `playbooks/release.md` (CI verde y smoke antes de etiquetar).
* **Guardarraíl**: `scripts/ai/guards.sh` comprueba `setId` único en cada
  `Session.Builder` y avisa de `runBlocking` en `player/` y `service/`. Probado
  contra `main`, donde detecta `MusicService` y `PlyrMediaLibraryService`.
* **Corregido**: `LazyTrackSource` convierte excepciones no-IO de la resolución
  en `IOException`, para que ExoPlayer las trate como error de reproducción.

## 2026-12-01

* **Actualizado**: Android Auto usa el reproductor de `MusicService` (una sola instancia) y
  resuelve las pistas al reproducir (`LazyTrackSource`, esquema `plyr-track://`) en vez de
  resolver toda la lista antes de responder al coche.
* **Corregido**: la búsqueda notifica resultados (`notifySearchResultChanged`); el coche la
  mostraba vacía. Búsqueda y paginación en `CarLibrary` con tests.
* **Actualizado**: Android Auto pinta listas y pistas como rejilla (`CATEGORY_GRID` / `GRID`) y
  las portadas van recortadas al cuadrado (`CarArtwork`), embebidas en los metadatos.

## 2026-11-24

* **Añadido**: propuesta `player-viewmodel-orchestrator.md` (plan para extraer orquestación de cola a `:core`).

* **Actualizado**: política de ramas/pushes para añadir borrado de rama post-merge
  (local y remota) tras CI/auto-release exitosos.

* **Actualizado**: roadmap de Android Auto reflejado en README (descriptor, servicio de
  biblioteca y reproducción implementados; queda validación en dispositivo).

* **Actualizado**: política de ramas/pushes para permitir al agente hacer push,
  PR, merge y cierre de PRs con permiso explícito del usuario, y para exigir
  preguntar el tipo de auto-release (`skip`/`patch`/`minor`/`major`) antes de
  crear un PR.

Formato: fecha ISO descendente, una entrada por cambio relevante. No borres
entradas antiguas: el historial sirve para saber si un concepto sigue vigente.

## 2026-11-10

* **Actualizado**: Gradle wrapper 9.8.2 → 9.9.0, AGP 9.5.0 → 9.5.1 y KSP 2.3.12 → 2.3.13.
  Se mantienen sin cambio NewPipe v0.26.5 (requiere prueba de reproducción real) y
  `targetSdk` 36 (requiere prueba en dispositivo).

## 2026-11-09

* **Migrado**: build a AGP built-in Kotlin y DSL nuevo (`android.builtInKotlin=true`,
  `android.newDsl=true`); eliminado el plugin `org.jetbrains.kotlin.android` de `:app`
  y del catálogo. Validado con `./gradlew help` y compilación.

## 2026-11-09

* **Migrado**: build a AGP built-in Kotlin y DSL nuevo (`android.builtInKotlin=true`,
  `android.newDsl=true`); eliminado el plugin `org.jetbrains.kotlin.android` de `:app`
  y del catálogo. Validado con `./gradlew help` y compilación.

## 2026-11-05

* **Creación**: bundle OKF v0.2 inicial con restricciones, sistemas, dominio,
  decisiones, playbooks y glosario.
* **Creación**: conceptos de paridad Android/escritorio y de contratos
  persistidos (`sync-format`, `library-and-likes`, `queue-and-window`).
* **Movido**: `web-port.md` a `proposals/web-port.md`, marcado como `draft`.
* **Añadido**: configuración de OpenCode (`opencode.jsonc`), comandos `/context`,
  `/verify` y `/review`, y subagentes de solo lectura `verifier` y `reviewer`.
* **CI**: job `guardrails` (guards + OKF + mapa) y `:core:testAndroidHostTest`
  en el job de tests; plantillas de pull request e issue.
* **Corregido**: el validador OKF acepta las fechas que PyYAML resuelve a
  `date`/`datetime`, y las notas al pie de los source sets de `:core`.
* **Añadido**: restricción de ramas y pushes. `main` es producción y solo la
  toca el usuario; cada implementación o fix va en una rama propia, con commits
  locales y sin push del agente. No hay rama `develop`.
* **Implementado**: `.github/workflows/release-on-merge.yml` dispara
  `auto-release.yml` al mergear un PR en `main`. El salto
  `patch`/`minor`/`major` sale de las etiquetas `release:*` y se resuelve en
  `scripts/ai/release_bump.py`, con tests en `scripts/ai/test_release_bump.py`.
  Sin etiqueta se usa `patch`; `release:skip` no publica.

## 2026-11-05

* **Eliminado**: todo el código NFC (NfcReader, NfcTagEvent, NfcPulse, NfcScanEvent
  y el flujo de escritura NFC en QRDialog). Se conserva la navegación de listas
  mediante `ScanEvent` (movido a `app/src/main/java/com/plyr/utils/ScanEvent.kt`).
* **Actualizado**: `okf/domain/qr-nfc.md` y `okf/systems/android-app.md` para
  reflejar la eliminación de NFC.
