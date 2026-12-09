# Matriz de pruebas · HU-094 — Métricas agregadas

- **Versión evaluada** · cambios locales de HU-094 sobre `e54c387`, rama `dev/alex-garzon`.
- **Fuentes** · matriz de costo por punto, fila 115. Product Backlog, fila 95. Decisión aprobada sobre el estado actual `Publicada`.
- **Ejecución automatizada** · `:app:testDebugUnitTest`, 893 pruebas del proyecto y 18 de HU-094. La evidencia de los casos automatizados corresponde a los reportes JUnit. Los casos manuales requieren una sesión de prueba y evidencia del entorno.
- **Alcance del conteo** · reportes de moderación recibidos en todos sus estados. Las misiones en actividad abarcan `Publicada`, `Asignada` y `En progreso`. Los grupos de publicadas y en actividad se superponen.

| Criterio | Requisito |
|---|---|
| CA-01 | El moderador puede abrir la vista dedicada desde el panel administrativo. |
| CA-02 | Se muestran las tarjetas de misiones publicadas, completadas, en actividad y reportes recibidos. |
| CA-03 | El total en actividad incluye los tres estados documentados. |
| CA-04 | Los valores se leen del conteo consolidado disponible para el moderador. |

## Casos de prueba

| ID del caso | ID de la HU | Criterio | Caso | Tipo | Prioridad | Precondiciones | Datos | Pasos | Resultado esperado | Resultado obtenido | Estado | Evidencia | Observaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| CP-HU094-001 | HU-094 | CA-01 | Autorizar moderador | Unitaria | Alta | Rol simulado | moderator, cuatro totales distintos | Consultar caso de uso | Retorna los cuatro valores del repositorio | Resultado esperado confirmado | Aprobado | `GetPublicationMetricsUseCaseTest.moderatorReceivesAllFourAggregates` | Ejecutado en JVM. |
| CP-HU094-002 | HU-094 | CA-01 | Denegar otros roles | Unitaria | Alta | Repositorio simulado | Roles usuario y admin, entre otros | Consultar caso de uso por rol | Acceso denegado sin consultar totales | Resultado esperado confirmado | Aprobado | `GetPublicationMetricsUseCaseTest.deniesRolesWithoutModeratorPermissionsBeforeReadingTotals` | Ejecutado en JVM. |
| CP-HU094-003 | HU-094 | CA-01 | Sesión ausente | Unitaria | Alta | Repositorio simulado | SessionRequired | Consultar caso de uso | Conserva el error de sesión y no consulta los totales | Resultado esperado confirmado | Aprobado | `GetPublicationMetricsUseCaseTest.preservesMissingSessionFailureWithoutReadingTotals` | Ejecutado en JVM. |
| CP-HU094-004 | HU-094 | CA-04 | Error de origen | Unitaria | Alta | Rol moderador | Error de repositorio | Solicitar totales | Devuelve el error sin sustituir los totales por ceros | Resultado esperado confirmado | Aprobado | `GetPublicationMetricsUseCaseTest.returnsRepositoryFailureInsteadOfZeroCounts` | Ejecutado en JVM. |
| CP-HU094-005 | HU-094 | CA-04 | Cancelar consulta | Unitaria | Media | Rol moderador | CancellationException | Cancelar el caso de uso | Propaga la cancelación | Resultado esperado confirmado | Aprobado | `GetPublicationMetricsUseCaseTest.cancellationPropagatesInsteadOfBecomingAFailedResult` | Ejecutado en JVM. |
| CP-HU094-006 | HU-094 | CA-02, CA-04 | Cargar cuatro tarjetas | Unitaria | Alta | Respuesta demorada | 23, 10, 30, 7 | Cargar y completar la consulta | Pasa de carga a éxito con los cuatro valores | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.exposesLoadingThenAllFourTotals` | Ejecutado en JVM. |
| CP-HU094-007 | HU-094 | CA-04 | Mostrar resultados en cero | Unitaria | Alta | Consulta exitosa | 0, 0, 0, 0 | Cargar métricas | Expone éxito con cuatro ceros | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.zeroCountsAreAValidSuccess` | Ejecutado en JVM. |
| CP-HU094-008 | HU-094 | CA-01 | Informar acceso denegado | Unitaria | Alta | Caso de uso devuelve AccessDenied | Rol no autorizado | Cargar métricas | Estado AccessDenied | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.accessDeniedHasItsOwnState` | Ejecutado en JVM. |
| CP-HU094-009 | HU-094 | CA-01 | Distinguir falta de sesión | Unitaria | Alta | Caso de uso devuelve SessionRequired | Sesión ausente | Cargar métricas | Error de sesión identificable | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.missingSessionRemainsDistinguishableFromANetworkFailure` | Ejecutado en JVM. |
| CP-HU094-010 | HU-094 | CA-04 | Reintentar tras falla de red | Unitaria | Alta | Fallo inicial simulado | Excepción con causa IOException | Cargar, restablecer respuesta y reintentar | Estado de red y después cuatro totales | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.wrappedNetworkFailureAllowsRetry` | Ejecutado en JVM. |
| CP-HU094-011 | HU-094 | CA-04 | Informar fallo del servidor | Unitaria | Media | Respuesta fallida | Excepción no tipada | Cargar métricas | Estado ServerError | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.unexpectedExceptionBecomesServerError` | Ejecutado en JVM. |
| CP-HU094-012 | HU-094 | CA-04 | Evitar cargas simultáneas | Unitaria | Media | Consulta en curso | Dos solicitudes y un refresco posterior | Cargar, repetir antes de la respuesta y refrescar después | Ignora la solicitud concurrente y acepta el siguiente refresco | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.ignoresOverlappingLoadsAndCanRefreshAfterSuccess` | Ejecutado en JVM. |
| CP-HU094-013 | HU-094 | CA-01, CA-04 | Salir durante la carga | Unitaria | Alta | Consulta en curso | Resultado anterior y posterior acceso denegado | Salir, completar el origen anterior y reentrar | La consulta anterior se cancela y se comprueba acceso de nuevo | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.leavingCancelsPendingLoadAndReenteringChecksAccessAgain` | Ejecutado en JVM. |
| CP-HU094-014 | HU-094 | CA-01 | Limpiar totales al salir | Unitaria | Alta | Totales ya visibles | Cuatro totales válidos | Salir de la pantalla | Estado sin los totales de la visita anterior | Resultado esperado confirmado | Aprobado | `PublicationMetricsViewModelTest.leavingClearsPreviouslyLoadedTotals` | Ejecutado en JVM. |
| CP-HU094-015 | HU-094 | CA-02, CA-03, CA-04 | Enviar conteos exactos y filtros | Integración local | Alta | Motor HTTP simulado | Totales 2500, 420, 3100 y 14 | Consultar repositorio e inspeccionar peticiones | Cuatro HEAD con count=exact, filtros correctos y totales de cabecera | Resultado esperado confirmado | Aprobado | `AdminRepositoryImplPublicationMetricsTest.requestsExactTotalsWithoutDownloadingRows` | Transporte simulado en JVM. |
| CP-HU094-016 | HU-094 | CA-04 | Interpretar conteo cero | Integración local | Alta | Motor HTTP simulado | Content-Range con total 0 | Consultar repositorio | Retorna cuatro ceros reales | Resultado esperado confirmado | Aprobado | `AdminRepositoryImplPublicationMetricsTest.acceptsZeroExactCounts` | Transporte simulado en JVM. |
| CP-HU094-017 | HU-094 | CA-04 | Falta el total de reportes | Integración local | Alta | Motor HTTP simulado | Respuesta de reportes sin Content-Range | Consultar repositorio | Falla la consulta y no devuelve un cero inventado | Resultado esperado confirmado | Aprobado | `AdminRepositoryImplPublicationMetricsTest.failsInsteadOfReportingZeroWhenAnExactCountIsMissing` | Transporte simulado en JVM. |
| CP-HU094-018 | HU-094 | CA-04 | Falta un total de misiones | Integración local | Alta | Motor HTTP simulado | Respuesta de publicadas sin Content-Range | Consultar repositorio | Falla la consulta de misión | Resultado esperado confirmado | Aprobado | `AdminRepositoryImplPublicationMetricsTest.failsWhenAMissionCountIsMissing` | Transporte simulado en JVM. |
| CP-HU094-019 | HU-094 | CA-01, CA-02 | Abrir y volver desde la vista pixel | Manual dispositivo | Alta | Sesión de moderador y APK debug | Pantalla estrecha y tamaño de fuente aumentado | Abrir Panel administrativo → Métricas agregadas, desplazar, probar atrás de la app y del sistema | Cuatro tarjetas legibles, estilo pixel y retorno al panel | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-020 | HU-094 | CA-02, CA-03, CA-04 | Conciliar estados y reportes | Manual integración | Alta | Datos conocidos en entorno de prueba y sesión de moderador | 2 Publicadas, 3 Asignadas, 1 En progreso, 4 Completadas, 1 Borrador, 1 Cancelada y 5 reportes de varios estados | Comparar las tarjetas con el conteo SQL en un entorno sin otros registros o comparar incrementos respecto a la línea base | Totales 2, 4, 6 y 5 para ese conjunto. Borrador y Cancelada quedan fuera de las tres métricas de misión | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-021 | HU-094 | CA-04 | Confirmar visibilidad efectiva del moderador | Manual integración | Alta | RLS del entorno y moderador autenticado | Misiones de otro publicador, incluida una oculta con estado Publicada si está disponible | Comparar los resultados de Android con los totales de control | El moderador ve los totales globales. La visibilidad de filas en la lista pública no limita el consolidado | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-022 | HU-094 | CA-01 | Cambiar de cuenta | Manual seguridad | Alta | Cuentas de moderador y usuario regular | Dos sesiones distintas | Consultar métricas como moderador, salir, cerrar sesión e ingresar como usuario regular | El usuario no ve el acceso administrativo ni valores de la sesión anterior | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-023 | HU-094 | CA-01 | Verificar origen del rol y protección de filas | Manual Supabase | Alta | Editor SQL y cuentas de prueba | Permisos de perfiles, RLS de misiones y reportes | Revisar las políticas y permisos con el diagnóstico y contrastar el acceso con sesiones reales | El rol no se puede editar desde clientes comunes y las filas de reportes siguen sujetas a RLS | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-024 | HU-094 | CA-04 | Sin conexión y recuperación | Manual dispositivo | Alta | Sesión moderador, app recién abierta | Modo avión y red restablecida | Abrir Métricas agregadas sin red y reintentar al reconectar | La falla es visible. El reintento muestra los totales sin presentar ceros falsos | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-025 | HU-094 | CA-04 | Conteo mayor que una página | Manual integración | Media | Entorno de prueba con volumen suficiente | Más filas que el límite de respuesta | Comparar conteo de control y tarjeta correspondiente | La tarjeta muestra el total completo, no el tamaño máximo de la página | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-026 | HU-094 | CA-04 | Base sin datos | Manual integración | Media | Entorno aislado con moderador | Sin misiones ni reportes | Abrir la vista de métricas | Se ven cuatro ceros y no aparece un error | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |
| CP-HU094-027 | HU-094 | CA-01 | Regresión del panel administrativo | Manual dispositivo | Alta | Sesión de moderador | Panel previo y cola de moderación | Abrir panel, entrar a la cola, volver y verificar salida de sesión | Se conservan indicadores previos y flujos de navegación y cierre de sesión | Sin ejecución | Pendiente de ejecución | — | Registrar fecha, versión y captura o totales observados. |

## Conciliación opcional en Supabase

Ejecutar este único bloque en **SQL Editor** para obtener totales de control y revisar los permisos existentes. La cuenta del editor puede ver todas las filas. Comparar la primera salida con la app iniciada como moderador. Confirmar que las políticas de lectura incluyen al moderador y que los clientes carecen de permiso efectivo para editar `profiles.role`. Si hay una diferencia, conservar los resultados y revisar las políticas o las concesiones antes de dar por aprobados los casos de integración. Este bloque solo consulta el esquema y los totales.

```sql
BEGIN TRANSACTION READ ONLY;

SELECT count(*) FILTER (WHERE status = 'Publicada') AS publicadas,
       count(*) FILTER (WHERE status = 'Completada') AS completadas,
       count(*) FILTER (WHERE status IN ('Publicada', 'Asignada', 'En progreso')) AS en_actividad,
       (SELECT count(*) FROM public.moderation_reports) AS reportes_recibidos
FROM public.missions;

SELECT roles.rol,
       has_column_privilege(roles.rol, 'public.profiles', 'role', 'UPDATE') AS puede_actualizar_rol
FROM (VALUES ('anon'), ('authenticated')) AS roles(rol);

SELECT c.relname AS tabla, c.relrowsecurity AS rls_activo
FROM pg_class AS c
WHERE c.oid IN ('public.missions'::regclass, 'public.moderation_reports'::regclass);

SELECT tablename, policyname, permissive, roles, cmd, qual
FROM pg_policies
WHERE schemaname = 'public'
  AND tablename IN ('missions', 'moderation_reports')
  AND cmd IN ('SELECT', 'ALL')
ORDER BY tablename, policyname;

COMMIT;
```
