package com.groovycow.misionessecundarias.domain.model

/** Apelación de una cuenta suspendida, vista por moderación (HU-107). */
data class AccountAppeal(
    val id: String,
    val userId: String,
    val nickname: String,
    val reason: String,
    val status: String,
    val createdAt: String,
    val cause: String? = null,
    val response: String? = null,
    val reviewedAt: String? = null,
) {
    /** `true` mientras moderación no la haya aprobado ni rechazado. */
    val isPending: Boolean get() = status == AppealStatus.PENDING || status == AppealStatus.IN_REVIEW
}

/** Apelación de la suspensión vigente del usuario autenticado (HU-102). */
data class MyAppeal(
    val status: String,
    val reason: String,
    val response: String? = null,
    val createdAt: String? = null,
    val reviewedAt: String? = null,
)

/** Estados de `user_appeals.status`. */
object AppealStatus {
    const val PENDING = "Pendiente"
    const val IN_REVIEW = "En revisión"
    const val ACCEPTED = "Aceptada"
    const val REJECTED = "Rechazada"
}
