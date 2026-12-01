# Spec: Solicitud de rendición anticipada (HU-062)

## Requisitos

- El publicador de una misión "En progreso" con solucionadores aceptados y menos del 100% ve "Finalizar / Rendición".
- Antes de enviarla se pide confirmación, indicando las aprobaciones necesarias.
- Se requiere al menos el 70% de los solucionadores, redondeando hacia arriba.
- Solo puede haber una votación abierta por misión; mientras exista, el panel muestra su estado.
- La votación de los solucionadores y el cierre de la misión corresponden a HU-063.

## Escenarios

### Solicitud de cierre

```gherkin
Dado que administro una misión en curso al 50% con 4 solucionadores
Cuando toco "Finalizar / Rendición" y confirmo
Entonces el panel muestra la votación abierta
Y que se requieren 3 de 4 aprobaciones
```
