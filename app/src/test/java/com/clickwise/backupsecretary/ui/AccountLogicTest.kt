package com.clickwise.backupsecretary.ui

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountLogicTest {

    @Test fun valid() = assertTrue(validatePasswordChange("vieja123", "nueva1234", "nueva1234").ok)

    @Test fun empty() {
        val e = validatePasswordChange("", "", "")
        assertNotNull(e.current); assertNotNull(e.new); assertNotNull(e.confirm)
    }

    @Test fun tooShort() {
        val e = validatePasswordChange("vieja123", "corta", "corta")
        assertNotNull(e.new); assertNull(e.current)
    }

    @Test fun mismatch() {
        val e = validatePasswordChange("vieja123", "nueva1234", "otra12345")
        assertNotNull(e.confirm); assertNull(e.new)
    }

    @Test fun sameAsCurrent() =
        assertNotNull(validatePasswordChange("igual1234", "igual1234", "igual1234").new)
}
