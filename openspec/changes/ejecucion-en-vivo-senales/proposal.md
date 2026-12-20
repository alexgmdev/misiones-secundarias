# Propuesta: ejecución en vivo y señales del grupo (Sprint 3)

## Alcance
HU-056, HU-057, HU-052, HU-058, HU-059, HU-061, HU-062 y HU-063, en ese orden.
Este cambio se especifica historia por historia; cada historia tiene su especificación en `specs/`.

## Decisiones
- La HU-060 quedó reemplazada por el checklist: el progreso sale solo de las tareas cumplidas.
- HU-056 agrega el tipo de pausa `respiracion` junto a la pausa breve, sin cambiar los registros existentes.

## Reversa (HU-056)
Borrar las filas con `kind = 'respiracion'` y restaurar la restricción anterior (ver la migración).
