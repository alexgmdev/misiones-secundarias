# Spec: Pausa de respiración (HU-056)

## Requisitos

- El panel de ejecución del publicador incluye la casilla "Pausa de respiración" junto a las demás pausas.
- Marcarla o desmarcarla se guarda en `mission_pauses` con `kind = 'respiracion'`.
- Los solucionadores aceptados ven que la misión está en pausa por respiración.

## Escenarios

### Marcar la pausa de respiración

```gherkin
Dado que el publicador está en el panel de una misión en progreso
Cuando marca la casilla "Pausa de respiración"
Entonces la pausa queda registrada como activa
Y los solucionadores aceptados ven "Misión en pausa: Respiración"
```

### Desmarcar la pausa

```gherkin
Dado que la pausa de respiración está activa
Cuando el publicador desmarca la casilla
Entonces la pausa queda inactiva
Y desaparece el aviso de respiración
```
