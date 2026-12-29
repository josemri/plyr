---
type: Constraint
title: "Seguridad de las releases"
description: "Qué tiene que pasar antes de que un cambio llegue a usuarios, y qué no detectan los tests. Nació del crash de v1.6.5/v1.6.6 al empezar a reproducir: los tests JVM y el lint estaban verdes."
resource: repo://scripts/ai/guards.sh
tags: [release, crash, media3, android-auto, ci, seguridad]
module: repo
generated: { by: human:josep, at: 2026-12-02T00:00:00Z }
status: stable
stale_after: 2027-06-02
tests: [scripts/ai/guards.sh]
---

# Qué pasó

En v1.6.5 y v1.6.6 la app se cerraba al empezar a reproducir una canción. El
cambio que lo introdujo (`b1a8a61`, Android Auto) añadió a
`PlyrMediaLibraryService` una `MediaLibrarySession` sobre el mismo `ExoPlayer`
que ya tenía `MusicService`, **sin `setId`**. Ambas sesiones usaban el ID
por defecto `""`, y Media3 lanza `IllegalStateException("Session ID must be
unique")` al crear la segunda. Como el servicio se enlaza cuando el sistema o
un coche conectan con él, el fallo llega justo al arrancar la reproducción y
mata el proceso.

# Por qué no se vio

- **Tests JVM**: no levantan Services, `MediaSession` ni el binder. Ningún test
  de `app/src/test` cubre `PlyrMediaLibraryService` ni `MusicService`.
- **Tests instrumentados**: solo cubren cámara, SAF y un ejemplo; no hay job de
  emulador en CI.
- **Lint y detekt**: no razonan sobre el ciclo de vida de Media3. El único fallo
  que vieron fue un `@OptIn` que faltaba.
- **Release**: hasta esta corrección, `auto-release.yml` no esperaba a que CI
  pasara en el commit que publica. Un PR mergeado con CI roja se publicaba igual.
  Se añadió un job `ci-gate` que lo bloqueaba, pero GitHub no entregaba de forma
  fiable los eventos de CI y la consulta no encontraba el run del commit, así que
  se retiró temporalmente (PR #31).

# Reglas

1. **Sesiones Media3 con ID propio.** Cada `MediaSession.Builder` y
   `MediaLibrarySession.Builder` lleva `setId(...)` con un valor no vacío y
   distinto de cualquier otro del proceso. `scripts/ai/guards.sh` lo comprueba
   (sección «Sesiones de Media3»). Añadir una sesión nueva exige revisar esa
   sección.
2. **Excepciones fuera del hilo principal.** Lo que corre en el hilo de carga de
   ExoPlayer (p. ej. `LazyTrackSource`) no deja escapar excepciones que no sean
   `IOException`: se convierten en error de reproducción, no en cierre de la app.
   `runBlocking` en `player/` o `service/` es un aviso del guardarraíl.
3. **Cambios de reproducción o servicios: smoke en dispositivo.** Todo cambio en
   `app/src/main/java/com/plyr/service`, `player`, el manifest o Android Auto
   necesita el [smoke de reproducción](../playbooks/playback-smoke.md) antes de
   etiquetar la release. El PR declara si se hizo y en qué dispositivo.
4. **CI verde en el commit publicado.** El job `ci-gate` de `auto-release.yml`
   consulta las ejecuciones de `ci.yml` sin filtros de `head_sha` (los filtros no
   devuelven runs recientes de forma fiable) y selecciona el SHA en `jq`. Si el HEAD
   es un commit `[skip ci]` (bump de una release), sube por los padres hasta el
   último commit con código. Quitarlo o debilitarlo requiere permiso explícito del
   usuario.
5. **Un crash se investiga antes de publicar otro arreglo.** Con el log en la
   mano (`FATAL EXCEPTION`, `Session ID must be unique`, stack del servicio) se
   escribe el test o el guardarraíl que lo habría parado, en la misma rama.
6. **Hotfix por patch.** Un arreglo de crash sale como `release:patch` del PR
   correspondiente. No se revierte `versionCode` ni se reescribe el tag.

# Qué no sustituye esto

Los guardarraíles cazan patrones conocidos. No prueban que la app arranque en
un móvil real. Por eso la regla 3 sigue siendo necesaria aunque el guardarraíl
esté verde.
