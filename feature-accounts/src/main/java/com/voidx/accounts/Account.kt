package com.voidx.accounts

import kotlinx.serialization.Serializable

enum class AccountType { MICROSOFT, OFFLINE }

@Serializable
data class Account(
    val uuid: String,
    val username: String,
    val type: AccountType,
    val msRefreshToken: String? = null,
    val mcAccessToken: String? = null,
    val mcExpiresAtMillis: Long = 0L
) {
    val label: String
        get() = if (type == AccountType.OFFLINE) "$username (offline, cannot join online-mode servers)" else username
}
