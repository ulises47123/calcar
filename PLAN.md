# Calcar — plan

App Android para calcar dibujos: la cámara es el fondo y encima se muestra una imagen de la galería.

## Funciones
1. Cámara a pantalla completa (CameraX) + permiso de cámara.
2. Imagen de la galería (selector de fotos del sistema, sin permisos extra) superpuesta.
3. Gestos sobre la imagen: arrastrar, zoom con pellizco y rotar con dos dedos.
4. Control de opacidad (deslizador).
5. Anclar: bloquea la imagen para no moverla sin querer. Con la imagen anclada, tocar la pantalla enfoca ahí.
6. Pantalla siempre encendida mientras la app está abierta (no entra en reposo).
7. Enfoque: modo Auto o Manual con deslizador cerca ↔ lejos (Camera2 interop). Linterna.
8. Extras de calco: espejo horizontal y restablecer posición.
9. Al cerrar (atrás o salir) la app se elimina de recientes y su proceso se termina.

## Técnica
Kotlin + Jetpack Compose + CameraX. Sin servicios en segundo plano. minSdk 26.
Compilación con el JDK y Android SDK de `../mando/.tools` (ver `tools/env.sh`).

## Pasos
1. Esqueleto Gradle + manifiesto + icono.  2. Cámara.  3. Overlay y gestos.
4. Anclar / reposo / enfoque.  5. Salida limpia.  6. Compilar e instalar por adb.
