# Especificación: apelaciones de cuenta

## HU-107 Bandeja de apelaciones
- **Dado** un moderador activo, **cuando** abre "Apelaciones de cuenta", **entonces** ve las pendientes con usuario, fecha, causa de la suspensión y descargo.
- **Dado** que no hay pendientes, **entonces** ve el estado vacío.
- **Dado** un usuario que no es moderador, **entonces** la base de datos rechaza la consulta.

## HU-112 Aprobar
- **Dado** una apelación pendiente, **cuando** el moderador confirma "Sí, reactivar", **entonces** la cuenta vuelve a estar activa, la sanción queda "Revocada", la apelación "Aceptada" y el usuario recibe una notificación.

## HU-113 Rechazar
- **Dado** una apelación pendiente, **cuando** el moderador rechaza con una respuesta de 10 a 500 caracteres, **entonces** la apelación queda "Rechazada" y la cuenta sigue suspendida.
- **Dado** una respuesta de menos de 10 caracteres, **entonces** no se envía y se explica el motivo.
- **Dado** una apelación ya resuelta, **cuando** se intenta resolver otra vez, **entonces** se rechaza.

## HU-102 Cuenta suspendida
- **Dado** una cuenta suspendida sin apelación, **entonces** ve el formulario.
- **Dado** una apelación pendiente, **entonces** ve "Apelación en revisión" y no el formulario.
- **Dado** una apelación rechazada en la suspensión actual, **entonces** ve la respuesta y no puede apelar de nuevo.
- **Dado** una nueva suspensión posterior a una reactivación, **entonces** puede apelar otra vez.
