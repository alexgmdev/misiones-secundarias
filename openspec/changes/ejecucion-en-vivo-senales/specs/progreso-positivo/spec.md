# Spec: Señal de progreso positivo (HU-058)

## Requisitos

- Un solucionador aceptado en una misión "En progreso" puede enviar una señal de avance desde "Estado de las misiones".
- Cada toque envía una señal independiente, guardada en `mission_progress_signals`.
- El panel en vivo del publicador muestra las señales recientes con el nickname, de la más nueva a la más antigua.
- La señal es informativa: no cambia el progreso, que sale solo del checklist (reemplazo de HU-060).
- La tabla admite también el tipo `negativo`, que usará HU-059.

## Escenarios

### Notificación de avance positivo

```gherkin
Dado que participo en una misión en vivo
Cuando toco el botón de progreso positivo
Entonces veo la confirmación de que la señal fue enviada
Y el publicador ve en el panel que reporté un avance, con mi nickname
Y el porcentaje de progreso no cambia
```
