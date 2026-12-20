# Spec: Botón de estado de ánimo (HU-057)

## Requisitos

- Un solucionador aceptado en una misión "En progreso" ve un botón para alternar su ánimo en "Estado de las misiones".
- Sin respuesta previa se considera conforme.
- El estado se guarda en `mission_moods`, una fila por misión y solucionador (base para HU-052).
- Si marca disconformidad, el panel en vivo del publicador muestra una alerta prioritaria con su nickname.
- El ánimo no cambia el progreso de la misión.

## Escenarios

### Envío de alerta de disconformidad

```gherkin
Dado que participo en una misión en curso
Cuando marco que no estoy conforme
Entonces el publicador ve una alerta con mi nickname en el panel
```

### Recuperar la conformidad

```gherkin
Dado que marqué disconformidad
Cuando vuelvo a marcar que estoy conforme
Entonces la alerta desaparece del panel
```
