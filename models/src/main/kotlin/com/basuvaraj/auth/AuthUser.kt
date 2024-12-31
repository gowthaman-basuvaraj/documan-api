package com.basuvaraj.auth

import java.time.LocalDateTime

data class AuthUser(
    val userName: String,
    val tenant: Long?,
    val roles: List<String>,
    val token: String,
    val expiry: LocalDateTime,
    val plantIds: List<String>,
    val customer: Long?
)
