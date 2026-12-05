# Juan Entre Risas — Mi Editor Privado

Aplicación Android nativa en Kotlin + Jetpack Compose. Identidad de marca: **@juanentrerisas1985**.

## Compilar

Desde `android-editor/`:

```bash
gradle assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.

## Funciones implementadas en esta primera compilación

- Navegación nativa entre edición de vídeo, edición de foto y proyectos.
- Selector del sistema para vídeo y fotografía.
- Vista previa de vídeo con ExoPlayer.
- Recorte temporal de inicio y final mediante Media3 Transformer.
- Exportación MP4 H.264/AAC a `Movies/JuanEntreRisas`.
- Cambio de velocidad en previsualización y exportación.
- Formatos de salida 9:16, 1:1 y 16:9.
- Texto y logotipo opcional superpuestos en la exportación de vídeo.
- Edición fotográfica con recorte, filtros básicos, texto y marca opcional; descarga PNG en `Pictures/JuanEntreRisas`.
- Proyectos persistentes con Room: guardar, abrir, duplicar, borrar y marcar como publicado.
- Ajustes y aviso legal visibles.

## Pendiente de ampliar

La mezcla de pista musical/voz en off, subtítulos temporizados, plantillas gráficas completas, filtros de vídeo avanzados y recordatorios programados requieren una segunda iteración. No se presentan como terminados en esta versión.
