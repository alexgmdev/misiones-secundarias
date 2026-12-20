# Spec: Alertas de participantes (HU-061)

## Requisitos

- El panel en vivo lista en "Alertas de los participantes" las señales enviadas por los solucionadores.
- Cada alerta muestra la hora (Cali), el nickname y el tipo: avance, contratiempo o no conformidad.
- Se ordenan de la más nueva a la más antigua: las diez señales de progreso recientes y todas las no conformidades vigentes.
- Una alerta que llega con el panel abierto aparece además en una ventana emergente; las anteriores no.
- La lista reemplaza las tarjetas "Avisos de progreso" (HU-058/059) y "Alerta de ánimo" (HU-057).
- La hora del ánimo requiere `2026-11-30_mission_moods_updated_at.sql`; sin ella se muestra "--:--".

## Escenarios

### Visualización de una alerta

```gherkin
Dado que administro una misión en curso con el panel abierto
Cuando un solucionador envía un contratiempo
Entonces veo una ventana emergente con la hora, su nickname y el tipo de señal
Y la alerta queda en la lista del panel
```
