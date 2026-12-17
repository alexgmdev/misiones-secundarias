# Matriz de pruebas · HU-125 — Cifrado local

- **Versión evaluada** · cambios locales de HU-125 en `dev/alex-garzon`.
- **Fuente** · matriz de costo por punto compartida y alcance aprobado en la conversación.

| Criterio | Requisito verificable |
|---|---|
| CA-01 | Cifrar y autenticar datos usando una clave protegida por Android Keystore. |
| CA-02 | Migrar la sesión previa sin cerrar una sesión válida y respetar el cierre de sesión. |
| CA-03 | Usar Room con SQLCipher y excluir el almacenamiento protegido del backup. |

| ID del caso | ID de la HU | Criterio | Caso | Tipo | Prioridad | Precondiciones | Datos | Pasos | Resultado esperado | Resultado obtenido | Estado | Evidencia | Observaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| CP-HU125-001 | HU-125 | CA-01 | Cifrado autenticado con nonce nuevo | Unitaria | Alta | JVM | Clave y texto ficticios | Cifrar el mismo texto dos veces y descifrar ambos valores | Los resultados cifrados son distintos y ambos recuperan el texto original | Resultado esperado confirmado | Aprobado | `LocalEncryptionTest.eachWriteUsesAFreshNonceAndRoundTrips` | Ejecutado con testDebugUnitTest. |
| CP-HU125-002 | HU-125 | CA-01 | Rechazar datos no auténticos | Unitaria | Alta | JVM | Clave incorrecta, copia truncada y copia modificada | Ejecutar los tres casos de descifrado | Los tres se rechazan | Resultado esperado confirmado | Aprobado | `LocalEncryptionTest.modifiedCiphertextIsRejected, differentKeyCannotReadStoredData, truncatedCiphertextIsRejected` | Ejecutado con testDebugUnitTest. |
| CP-HU125-003 | HU-125 | CA-02 | Actualizar con una sesión existente | Manual | Alta | Instalación anterior con una cuenta de prueba iniciada | APK anterior y APK nuevo | Sobreinstalar el APK conservando datos. Abrir, cerrar y reabrir | La sesión se conserva y el registro anterior se retira tras verificar el cifrado | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Ejecutar en dispositivo de prueba y registrar versión. |
| CP-HU125-004 | HU-125 | CA-02 | Cerrar sesión después de migrar | Manual | Alta | Sesión migrada de cuenta de prueba | Cuenta A | Cerrar sesión, reiniciar el proceso y abrir | La sesión previa no se restaura | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Ejecutar en dispositivo de prueba y registrar versión. |
| CP-HU125-005 | HU-125 | CA-03 | Comprobar base y copias de seguridad | Manual | Alta | Dispositivo de prueba con una copia de misiones creada | Base Room y archivo de clave | Exportar la base de una instalación de prueba y consultar con SQLite convencional. Verificar ubicación de archivos | SQLite convencional no puede leer las filas. La sesión, la clave envuelta y la base se almacenan fuera del backup | Sin ejecución registrada | Pendiente de ejecución | Por adjuntar | Ejecutar en dispositivo de prueba y registrar versión. |
