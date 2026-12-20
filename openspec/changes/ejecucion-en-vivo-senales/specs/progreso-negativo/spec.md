# Spec: Señal de progreso negativo (HU-059)

## Requisitos

- Un solucionador aceptado en una misión "En progreso" puede enviar una señal de contratiempo (-%).
- El panel en vivo del publicador la muestra con el nickname, destacada en color de alerta.
- El aviso llega con la siguiente actualización del panel (cada 10 segundos).
- La señal es informativa: no cambia el progreso, que sale solo del checklist (reemplazo de HU-060).
- Reutiliza `mission_progress_signals` con el tipo `negativo`; no requiere migración.

## Escenarios

### Notificación de contratiempo

```gherkin
Dado que participo en una misión en vivo
Cuando toco el botón de progreso negativo
Entonces veo la confirmación de que la señal fue enviada
Y el publicador ve en el panel que reporté un contratiempo, con mi nickname
Y el porcentaje de progreso no cambia
```
