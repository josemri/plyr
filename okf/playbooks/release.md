---
type: Playbook
title: "Preparar una release"
description: "Cómo se publica plyr. La versión la incrementa el workflow; un agente no la toca a mano."
resource: repo://.github/workflows/auto-release.yml
tags: [release, versionado, firma, ci]
module: repo
generated: { by: human:josep, at: 2026-11-05T00:00:00Z }
status: stable
stale_after: 2027-05-05
---

# Antes

1. `main` verde en CI (`config`, `analysis`, `tests`, `guardrails`) **en el
   commit que se va a publicar**. El job `ci-gate` del workflow lo comprueba y
   bloquea la release si no está en `success`
   ([seguridad de las releases](../constraints/release-safety.md)).
2. `./run.sh verify full` verde en local (o incidencias documentadas).
3. `./run.sh okf-check` verde (valida el bundle y que el mapa esté al día).
4. Si el cambio toca servicios, reproductor o Android Auto: smoke de reproducción
   en dispositivo hecho y registrado en el PR ([playbook](playback-smoke.md)).
5. Changelog revisado: los mensajes de commit se usan para generarlo.

# Publicar

El workflow es **manual** (`workflow_dispatch`) con `bump: patch|minor|major`.
Hace:

1. Calcula versión y changelog.
2. Hace bump de `versionCode`/`versionName` en `app/build.gradle.kts`.
3. Compila APK firmado con R8 y guarda el informe de uso.
4. Crea release **draft** con `plyr.apk` y el cuerpo simplificado (commits +
   `**SHA-256:**` del APK).
5. Construye un instalable por SO (`.AppImage` en Linux, `.msi` en Windows,
   `.dmg` de Apple Silicon en macOS), firma Windows y notariza macOS.
6. Genera `sha256SUM.txt` con los cuatro binarios, publica la release
   versionada, crea el tag y refresca `latest` con los mismos 5 ficheros.
7. Si algo falla, borra draft y tag.

# Reglas para agentes

- **No cambies `versionCode`/`versionName`** en una tarea normal.
- No edites `auto-release.yml` sin permiso explícito.
- No imprimas secretos ni contenidos de `keystore.properties`.
- No publiques una release desde local: usa el workflow.
- Si un instalable falla, revisa `jpackage`/`jlink` y el icono antes de tocar la
  versión.

# Después

- Verifica que `latest` apunta a los 5 assets nuevos y que
  `sha256sum -c sha256SUM.txt` pasa al descargarlos.
- Comprueba `UpdateChecker` contra `latest`.
- Si cambió el formato de sync o el esquema, actualiza los conceptos y
  `okf/log.md`.
