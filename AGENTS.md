
# AGENTS.md

## Contexto del proyecto

Este es un proyecto académico colaborativo de una
aplicación Android llamada Misiones Secundarias.

Tecnologías identificadas:
- Kotlin.
- Jetpack Compose.
- MapLibre.
- Koin.
- Gradle.
- JUnit.
- Detekt.
- Git y GitHub.

## Reglas generales

- Respeta la arquitectura existente del proyecto.
- Sigue las convenciones de código actuales.
- Reutiliza componentes y funciones existentes.
- Limita los cambios a la historia de usuario asignada.
- Prioriza soluciones simples y mantenibles.
- No realices refactorizaciones ajenas a la tarea.

## Fuentes de requisitos funcionales

- La matriz de costo por punto es la fuente principal de requisitos funcionales para todas las historias de usuario.
- El Product Backlog es una referencia complementaria para consultar los criterios de aceptación.
- Si ambos documentos se contradicen, prevalece la matriz de costo por punto. Identifica explícitamente los criterios del backlog que se adapten.

## Proceso de desarrollo

- Analiza el código relacionado antes de modificarlo.
- Presenta un plan de implementación.
- Identifica los archivos que necesitas crear o modificar.
- Explica el motivo de cada modificación.
- Espera mi aprobación antes de implementar.
- Divide implementaciones grandes en pasos pequeños.
- Si necesitas modificar un archivo fuera del alcance
  aprobado, solicita autorización.

## Restricciones

Sin mi autorización explícita, no debes:

- Eliminar archivos existentes.
- Cambiar la arquitectura del proyecto.
- Agregar, eliminar o actualizar dependencias.
- Modificar configuraciones de Gradle.
- Cambiar contratos de API o modelos de datos.
- Modificar la estructura de la base de datos.
- Cambiar funcionalidades ajenas a la HU.
- Desactivar reglas de Detekt.
- Modificar tests existentes para ocultar errores.
- Ejecutar commits, push, merge o rebase.
- Ejecutar comandos destructivos de Git.
- Acceder a credenciales o exponer secretos.

## Calidad del código

- Respeta las reglas de Detekt.
- Maneja correctamente valores nulos y excepciones.
- Evita duplicar lógica de negocio.
- Mantén la compatibilidad con funcionalidades existentes.
- Agrega pruebas para las nuevas funcionalidades.
- Reporta errores preexistentes sin corregirlos
  automáticamente.

## Verificación

Después de cada implementación:

- Revisa las diferencias mediante git diff.
- Ejecuta las pruebas unitarias pertinentes.
- Verifica las reglas de análisis estático.
- Reporta los resultados reales de las pruebas.
- Indica qué aspectos requieren pruebas manuales.
- Como requisito académico, cada historia de usuario debe entregar una matriz de pruebas individual.
- Identifica la versión evaluada y vincula cada caso con su criterio de aceptación.
- Distingue pruebas automatizadas y manuales. Registra precondiciones, datos, pasos, resultado esperado, resultado obtenido, estado y evidencia.
- Usa los estados Aprobado, Fallido, Pendiente de ejecución y Bloqueado. Deja como pendiente todo caso sin evidencia suficiente.
- Respeta el formato establecido por el proyecto y entrega una tabla compatible con Excel o Google Sheets.

## Comunicación

- Responde en español.
- Explica las decisiones técnicas.
- No inventes requisitos ni reglas de negocio.
- Pregunta cuando existan ambigüedades.
- Indica los posibles riesgos de cada implementación.

## Entrega

Al finalizar una tarea, presenta:

1. Resumen de los cambios.
2. Archivos creados y modificados.
3. Justificación de los cambios.
4. Resultados de las pruebas.
5. Riesgos o problemas pendientes.
6. Pasos para verificar manualmente la funcionalidad.


## Gestión de base de datos

- La base de datos es compartida con otros integrantes
  del equipo.
- No ejecutes scripts SQL directamente sobre la base
  de datos.
- No solicites credenciales de acceso a la base de datos.
- No modifiques tablas, columnas, restricciones,
  funciones, triggers o políticas sin autorización.
- Analiza el esquema existente antes de proponer cambios.
- No inventes nombres de tablas o columnas.
- Identifica posibles impactos sobre otras historias
  de usuario y funcionalidades existentes.
- Genera scripts SQL separados del código Android.
- Incluye scripts de verificación y, cuando sea viable,
  scripts de reversión (rollback).
- Advierte si una operación puede provocar pérdida
  de datos o afectar la seguridad.
- Espera mi confirmación de que los scripts fueron
  ejecutados correctamente antes de implementar
  código que dependa de esos cambios.
- No asumas que una migración fue ejecutada sin
  evidencia de su resultado.
