# Spec: Porcentaje de ánimo del grupo (HU-052)

## Requisitos

- El panel en vivo del publicador muestra una barra de 0 % a 100 % con el ánimo del grupo.
- El porcentaje es la proporción de participantes aceptados que están conformes, redondeada.
- Quien no ha respondido cuenta como conforme (misma regla que HU-057).
- Se actualiza solo, con la misma frecuencia que el panel (cada 10 segundos).
- No se muestra sin participantes ni mientras no se hayan podido consultar los ánimos.
- No modifica el progreso de la misión.

## Escenarios

### Lectura del porcentaje de ánimo

```gherkin
Dado que hay 3 participantes y uno está disconforme
Cuando el publicador consulta el panel en vivo
Entonces la barra de ánimo muestra 67 %
```

### Actualización

```gherkin
Dado que el publicador está en el panel
Cuando un participante cambia su ánimo
Entonces la barra se actualiza sin salir de la pantalla
```
