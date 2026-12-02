---
type: Playbook
title: "Smoke de reproducción en dispositivo"
description: "Lista corta para comprobar en un móvil real que la app arranca y reproduce antes de publicar un cambio de servicios, reproductor o Android Auto."
resource: repo://app/src/main/java/com/plyr/service
tags: [smoke, dispositivo, media3, android-auto, release, crash]
module: app
generated: { by: human:josep, at: 2026-12-02T00:00:00Z }
status: stable
stale_after: 2027-06-02
---

# Cuándo

Obligatorio para cualquier PR que toque `app/src/main/java/com/plyr/service`,
`app/src/main/java/com/plyr/player`, el manifest (`<service>`, `<receiver>`,
intent-filters) o `automotive_app_desc.xml`. Se hace sobre el APK **release**
que va a publicarse o sobre un debug del mismo commit.

# Pasos

Dispositivo: un móvil real con Android 13 o superior. Si es posible, otro con
Android 14+ (restricciones de servicios en primer plano).

1. Instalar el build y **borrar datos** de la app una vez (arranque en frío).
2. Abrir la app, buscar una canción y pulsar play. Debe sonar sin cerrarse.
3. Pausa, reanudar, siguiente, anterior, seek. Ninguno debe cerrar la app.
4. Con música sonando, pulsar Home y abrir la app desde recientes.
5. Con música sonando, bloquear la pantalla y usar los controles de la
   notificación y de la pantalla de bloqueo.
6. Cerrar la app desde recientes con música sonando. El proceso puede morir,
   pero no debe haber un «la app se ha detenido».
7. Reproducir una canción **desde la lista de un coche o un auricular**
   (botón de media de auriculares) con la app cerrada. Es lo que dispara
   `PlyrMediaLibraryService`.
8. Si el cambio toca Android Auto: probar con Desktop Head Unit (DHU) o un coche
   real. Navegar a Listas, Favoritas, buscar y reproducir una pista.
9. Con el móvil enchufado por USB, mirar el log del proceso de la app:

   ```bash
   adb logcat --pid=$(adb shell pidof -s io.github.josemri.plyr) | rg -i "FATAL|Session ID|IllegalState|PlyrMediaLib|ExoPlayer|PlaybackException"
   ```

   Sin `FATAL EXCEPTION` ni `Session ID must be unique`.

# Registro

En el PR: dispositivo, versión de Android, build probado (commit o APK) y qué
pasos se hicieron. Si un paso no se pudo hacer, dilo; no lo marques como hecho.

# Si falla

- Un `FATAL EXCEPTION` en el log es bloqueante. Se arregla y se repite el smoke
  completo, no solo el paso que falló.
- No se etiqueta `release:*` hasta que el smoke pase.
