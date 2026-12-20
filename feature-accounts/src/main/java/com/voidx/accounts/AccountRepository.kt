package com.voidx.accounts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class Stored(val accounts: List<Account> = emptyList(), val activeUuid: String? = null)

data class AccountState(val accounts: List<Account>, val active: Account?)

class AccountRepository(private val store: SecureStore) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AccountState> = _state

    private fun load(): AccountState {
        val stored = store.read()?.let { runCatching { json.decodeFromString<Stored>(it) }.getOrNull() } ?: Stored()
        return AccountState(stored.accounts, stored.accounts.firstOrNull { it.uuid == stored.activeUuid })
    }

    private fun save(accounts: List<Account>, active: Account?) {
        store.write(json.encodeToString(Stored.serializer(), Stored(accounts, active?.uuid)))
        _state.value = AccountState(accounts, active)
    }

    /** Adds or replaces an account (matched by UUID + type) and makes it active. */
    fun upsert(account: Account) {
        val rest = _state.value.accounts.filterNot { it.uuid == account.uuid && it.type == account.type }
        save(rest + account, account)
    }

    fun setActive(uuid: String) {
        val cur = _state.value
        save(cur.accounts, cur.accounts.firstOrNull { it.uuid == uuid } ?: cur.active)
    }

    fun remove(uuid: String) {
        val cur = _state.value
        val left = cur.accounts.filterNot { it.uuid == uuid }
        save(left, if (cur.active?.uuid == uuid) left.firstOrNull() else cur.active)
    }
}
