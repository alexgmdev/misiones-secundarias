# Matriz de pruebas · HU-131 — Retroalimentación visual y háptica

- **Versión evaluada** · cambios locales sobre `497b02d` en `dev/alex-garzon`.
- **Fuente** · ficha HU-131 de la matriz de costo por punto compartida en la conversación.
- **Alcance evaluado** · Mis misiones.

| ID del caso | ID de la HU | Criterio | Caso | Tipo | Prioridad | Precondiciones | Datos | Pasos | Resultado esperado | Resultado obtenido | Estado | Evidencia | Observaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| CP-HU131-001 | HU-131 | CA-01 | Mostrar carga legible | Manual | Alta | Android en dispositivo de prueba | Red lenta o simulada | Abrir Mis misiones y observar mientras carga | Se lee el mensaje de carga y aparece un esqueleto sin destellos | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Registrar versión, dispositivo y evidencia. |
| CP-HU131-002 | HU-131 | CA-02 | Recuperar la consulta | Unitaria | Alta | Suite JVM disponible | Repositorio simulado con un fallo y un éxito | Cargar y reintentar | El fallo expone un error y el reintento exitoso lo limpia | Resultado esperado confirmado | Aprobado | `MyApplicationsFeedbackTest.failedLoadCanBeRetriedAndClearsTheErrorOnSuccess` | Ejecutada con testDebugUnitTest. |
| CP-HU131-003 | HU-131 | CA-02 | Reintentar desde el panel | Manual | Alta | Android en dispositivo de prueba | Teléfono sin red al abrir | Abrir Mis misiones, restaurar internet y pulsar Reintentar | El error permanece visible hasta reintentar y la lista se recupera | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Registrar versión, dispositivo y evidencia. |
| CP-HU131-004 | HU-131 | CA-03 | Consumir error y obtener confirmación | Unitaria | Alta | Suite JVM disponible | Cancelación simulada con fallo seguido de éxito | Cancelar dos veces y consumir el aviso entre intentos | El primer aviso se consume y el segundo es de éxito | Resultado esperado confirmado | Aprobado | `MyApplicationsFeedbackTest.failedCancellationCanBeConsumedAndFollowedByAConfirmation` | Ejecutada con testDebugUnitTest. |
| CP-HU131-005 | HU-131 | CA-03 | Confirmar o rechazar sin repetir avisos | Manual | Alta | Android en dispositivo de prueba | Android 11+ y postulación cancelable | Probar fallo y éxito. Repetir con hápticos desactivados y volver a la pantalla | Un solo snackbar por respuesta, el sistema respeta la preferencia háptica y un fallo conserva la postulación | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Registrar versión, dispositivo y evidencia. |
