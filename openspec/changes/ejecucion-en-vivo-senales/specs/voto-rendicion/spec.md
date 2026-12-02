# Spec: Votación de la rendición anticipada (HU-063)

## Requisitos

- El solucionador aceptado ve una ventana emergente en "Estado de las misiones" cuando hay una votación abierta.
- Puede "Aceptar Rendición" o "Rechazar", una sola vez; si cierra la ventana, puede abrirla con "Votar la rendición".
- Con al menos el 70% de aprobaciones (redondeado hacia arriba) la solicitud queda "aprobada" y la misión "Cancelada".
- Cuando el 70% ya es imposible, la solicitud queda "rechazada" y la misión continúa.
- La tarjeta del solucionador aceptado indica "Misión cancelada" cuando la misión queda así.
- La votación se resuelve en la base de datos; el publicador ve los votos en el panel.

## Decisiones (30-11-2026)

El texto del backlog disponible estaba incompleto. Se definió que la misión aprobada queda "Cancelada",
no "Completada", y que existe la opción de rechazar.

## Escenarios

### Aprobación alcanzando el 70%

```gherkin
Dado que hay una votación abierta en una misión con 4 solucionadores
Cuando el tercero acepta la rendición
Entonces la solicitud queda aprobada
Y la misión queda cancelada
```

### Rechazo

```gherkin
Dado que hay una votación abierta en una misión con 4 solucionadores
Cuando el segundo rechaza la rendición
Entonces la solicitud queda rechazada
Y la misión continúa en progreso
```
