package com.voidx.accounts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAccountsTest {
    @Test fun uuidIsStableAndVersion3() {
        val a = OfflineAccounts.uuidFor("Steve")
        assertEquals(a, OfflineAccounts.uuidFor("Steve"))
        assertEquals(3, a.version())
        assertNotEquals(a, OfflineAccounts.uuidFor("Alex"))
    }

    @Test fun validatesNames() {
        assertTrue(OfflineAccounts.isValidName("Void_X1"))
        assertFalse(OfflineAccounts.isValidName("ab"))
        assertFalse(OfflineAccounts.isValidName("has space"))
        assertFalse(OfflineAccounts.isValidName("a".repeat(17)))
    }

    @Test fun createLabelsOffline() {
        val acc = OfflineAccounts.create("Steve")
        assertEquals(AccountType.OFFLINE, acc.type)
        assertTrue(acc.label.contains("offline"))
    }
}
