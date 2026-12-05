# Rediseño visual — JUAN ENTRE RISAS 1985

Objetivo: rediseñar la interfaz Android usando OpenCut como referencia técnica de organización y flujo, sin copiar su identidad visual ni sustituir funciones existentes.

## Identidad visual
- Marca: JUAN ENTRE RISAS 1985.
- Paleta de marca: amarillo, rojo, azul y negro.
- Estética cómic/caricatura: viñetas, contornos marcados, formas dinámicas, bocadillos y acentos gráficos moderados.
- Mantener el logotipo/caricatura actual del proyecto; no generar ni sustituir el icono.
- Interfaz oscura como base, con tarjetas de alto contraste y acentos de marca.

## Experiencia móvil
- Diseñar primero para teléfonos Android, con controles táctiles grandes y jerarquía clara.
- Pantalla principal con cabecera de marca, acceso visible a vídeo/foto, área de previsualización, herramientas agrupadas y línea de tiempo.
- Navegación inferior o accesos principales compactos; evitar saturación.
- Botones de acción principales en amarillo/rojo, acciones secundarias en azul y fondos negros/azul muy oscuro.
- Textos en español.

## Reglas técnicas
- Conservar Kotlin, AndroidX, Media3, Room, MediaStore, WorkManager y las funciones ya implementadas.
- No borrar funciones de importación, edición, audio, texto, exportación ni galería.
- Mantener compatibilidad con minSdk 26.
- Cambiar solo presentación y composición cuando sea posible; no alterar la lógica de edición/exportación.
- La compilación debe terminar en BUILD SUCCESSFUL antes de dar por terminado el trabajo.


## Estado de corrección técnica

Se corrigen en `MainActivity.kt` las referencias de Media3 y las llamadas a los selectores de vídeo, fotografía y audio. La compilación debe ejecutarse usando las fuentes Android versionadas de `android-editor/`, sin sobrescribirlas con el ZIP inicial.
