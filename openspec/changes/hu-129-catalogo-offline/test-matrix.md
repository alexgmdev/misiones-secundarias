# Matriz de pruebas · HU-129 — Consulta offline de Misiones disponibles

- **Versión evaluada** · cambios locales de HU-129 en `dev/alex-garzon`.
- **Fuente** · matriz de costo por punto compartida y alcance aprobado en la conversación.

| Criterio | Requisito verificable |
|---|---|
| CA-01 | Consultar la última copia de Misiones disponibles e identificar la fecha de actualización. |
| CA-02 | Aislar por cuenta y limitar la copia a información de listado. |
| CA-03 | Actualizar la copia en segundo plano al recuperar una conexión. |

| ID del caso | ID de la HU | Criterio | Caso | Tipo | Prioridad | Precondiciones | Datos | Pasos | Resultado esperado | Resultado obtenido | Estado | Evidencia | Observaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| CP-HU129-001 | HU-129 | CA-01 | Mostrar copia local y observar su actualización | Unitaria | Alta | Repositorio simulado | Error de red, copia previa y copia nueva vacía | Cargar la lista y emitir la copia nueva | Se muestran los datos de la última copia guardada, incluso si la copia nueva está vacía | Resultado esperado confirmado | Aprobado | `OfflineMissionsViewModelTest.networkFailureShowsOnlyTheCachedSummaryAndUpdatesWhenSynced` | Ejecutado con testDebugUnitTest. |
| CP-HU129-002 | HU-129 | CA-02 | Conservar la autorización del servidor | Unitaria | Alta | Repositorio simulado | Error de autorización | Solicitar la lista con un error ajeno a conexión | Se muestra el error y no se usa la copia | Resultado esperado confirmado | Aprobado | `OfflineMissionsViewModelTest.nonNetworkFailureNeverUsesCachedData` | Ejecutado con testDebugUnitTest. |
| CP-HU129-003 | HU-129 | CA-02 | Aislar la pestaña de misiones propias | Unitaria | Alta | Repositorio simulado | Copia de Disponibles y una misión propia | Cambiar a Mis misiones y emitir otra copia | La pestaña propia conserva sus datos y carece de marca de copia | Resultado esperado confirmado | Aprobado | `OfflineMissionsViewModelTest.switchingToOwnMissionsClearsCachedStateAndStopsItsUpdates` | Ejecutado con testDebugUnitTest. |
| CP-HU129-004 | HU-129 | CA-02 | Consultar solo información de listado | Unitaria | Alta | JVM | Misión con ubicación exacta y datos de detalle | Proyectar una misión al catálogo offline | Se conservan los campos de listado y se excluyen coordenadas, punto de encuentro y datos de detalle | Resultado esperado confirmado | Aprobado | `OfflineMissionsViewModelTest.offlineSummaryOmitsPreciseLocationAndDetailData` | Ejecutado con testDebugUnitTest. |
| CP-HU129-005 | HU-129 | CA-01 | Leer después de reiniciar sin red | Manual | Alta | Sesión vigente y catálogo consultado en línea | Cuenta A, modo avión | Activar modo avión, cerrar el proceso y volver a consultar Disponibles | Se muestra la última copia con su fecha en hora de Cali, sin acceso al detalle | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Ejecutar en dispositivo de prueba y registrar versión. |
| CP-HU129-006 | HU-129 | CA-03 | Sincronizar al recuperar red | Manual | Alta | Se registró un fallo de red con sesión vigente | Cambios en la lista desde otra sesión | Restaurar conexión y observar el catálogo. Después pulsar Actualizar | La copia recibe la actualización y la consulta en línea recupera el mapa y el detalle | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Ejecutar en dispositivo de prueba y registrar versión. |
| CP-HU129-007 | HU-129 | CA-02 | Evitar datos de otra cuenta | Manual | Alta | Cuenta A tiene una copia. Cuenta B en el mismo dispositivo | Dos cuentas de prueba | Cerrar la sesión A, iniciar B y consultar sin red | B nunca recibe el catálogo de A | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Ejecutar en dispositivo de prueba y registrar versión. |
| CP-HU129-008 | HU-129 | CA-02 | Probar sin una copia previa | Manual | Alta | Cuenta nueva sin lectura exitosa del catálogo | Sin conexión | Abrir Disponibles | Se muestra el error con Reintentar y no una copia ajena ni una lista presentada como datos confirmados | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Ejecutar en dispositivo de prueba y registrar versión. |
