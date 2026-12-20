package com.voidx.accounts

import java.util.UUID

object OfflineAccounts {
    private val valid = Regex("^[A-Za-z0-9_]{3,16}$")

    fun isValidName(name: String) = valid.matches(name)

    /** Same algorithm vanilla uses for offline-mode servers. */
    fun uuidFor(name: String): UUID =
        UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(Charsets.UTF_8))

    fun create(name: String): Account {
        require(isValidName(name)) { "Username must be 3-16 characters: letters, numbers, underscore" }
        return Account(uuid = uuidFor(name).toString(), username = name, type = AccountType.OFFLINE)
    }
}
