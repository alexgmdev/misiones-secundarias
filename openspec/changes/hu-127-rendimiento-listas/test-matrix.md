# Matriz de pruebas · HU-127 — Rendimiento en listas

- **Versión evaluada** · cambios locales sobre `497b02d` en `dev/alex-garzon`.
- **Fuente** · ficha HU-127 de la matriz de costo por punto compartida en la conversación.
- **Alcance evaluado** · Gestión de postulantes.

| ID del caso | ID de la HU | Criterio | Caso | Tipo | Prioridad | Precondiciones | Datos | Pasos | Resultado esperado | Resultado obtenido | Estado | Evidencia | Observaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| CP-HU127-001 | HU-127 | CA-01 | Conservar agrupación y orden | Unitaria | Alta | Suite JVM disponible | Postulaciones aceptadas, pendientes, rechazadas y canceladas | Ejecutar la clasificación existente | Las pestañas conservan el orden y la asignación actual | Resultado esperado confirmado | Aprobado | `ApplicantsBoardTest.applicantsAreSplitIntoTabs` | Ejecutada con testDebugUnitTest. |
| CP-HU127-002 | HU-127 | CA-01 | Conservar cupos y permisos | Unitaria | Alta | Suite JVM disponible | Misión publicada con cupo disponible | Construir el tablero y comprobar decisiones | El contador coincide con las aceptadas y se conservan las acciones | Resultado esperado confirmado | Aprobado | `ApplicantsBoardTest.aPublishedMissionWithRoomAllowsBothDecisions` | Ejecutada con testDebugUnitTest. |
| CP-HU127-003 | HU-127 | CA-02 | Actualizar filas con estabilidad | Manual | Alta | Android en dispositivo de prueba | Misión con 100 o más postulaciones de prueba | Alternar pestañas, hacer scroll y aceptar o rechazar desde Nuevas | Los conteos y filas se actualizan sin duplicados ni cambios espurios de orden | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Registrar versión, dispositivo y evidencia. |
| CP-HU127-004 | HU-127 | CA-02 | Medir cuadros y recomposiciones | Manual | Alta | Android en dispositivo de prueba | Dispositivo de referencia a 60 Hz y compilación representativa | Repetir desplazamientos sobre los mismos datos antes y después. Capturar tiempos de cuadro y recomposiciones | La medición documenta cuadros tardíos y comprueba el objetivo de 60 FPS en el escenario acordado | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Registrar versión, dispositivo y evidencia. |
