# Filtros de "Ver misiones"

## Disponibles
- **Dado** que existen misiones en distintos estados
- **Cuando** abro "Disponibles"
- **Entonces** solo veo las publicadas.

## Combinar filtros
- **Dado** que elijo modalidad, fecha, categorías, recompensa y personas que busca
- **Cuando** aplico los filtros
- **Entonces** veo solo las misiones que cumplen todos los criterios
- **Y** el botón indica cuántas misiones veré.

## Varias categorías
- **Dado** que elijo dos categorías
- **Entonces** veo las misiones de cualquiera de las dos.

## Cuándo (hora de Cali)
- "Hoy": la fecha es hoy.
- "Esta semana": entre hoy y los próximos 6 días.
- "Fin de semana": sábado o domingo dentro de esos días.
- "Por acordar": la misión no tiene fecha.

## Distancia
- **Dado** que elijo una distancia y la app conoce mi ubicación
- **Entonces** solo veo misiones de campo dentro de ese radio, con distancia aproximada.
- **Y** si no conoce mi ubicación, la distancia no oculta misiones y se avisa.

## Orden
- "Más próximas": primero las futuras por fecha, luego sin fecha y al final las pasadas (la más reciente primero).
- "Más cercanas": por distancia; sin distancia al final.
- "Más recientes": por fecha de creación.

## Mis misiones
- Permite filtrar por estado. La distancia no aplica.

## Estados
- Sin resultados con filtros: ofrece "Limpiar filtros".
- Sin misiones propias: ofrece "Publicar misión".
- Error de carga: ofrece "Reintentar".
