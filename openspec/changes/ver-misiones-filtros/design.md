# Diseño

- `MissionFilters` (dominio) reúne los criterios; `FilterMissionsUseCase` filtra, ordena
  y calcula la distancia. Recibe la fecha actual para poder probarse.
- `MissionViewModel` conserva filtros, pestaña y ubicación, y publica los resultados.
- Componentes del kit en `ui/theme/PixelKit.kt` para que otras vistas los reutilicen.
- La vista usa Press Start 2P, la fuente que ya emplea la aplicación, en lugar de la
  VT323 del kit.
- La vista `public_missions` redondea la ubicación, por eso la distancia es aproximada.
- `getMyMissions` no entrega la ubicación en texto, así que la distancia no aplica allí.
