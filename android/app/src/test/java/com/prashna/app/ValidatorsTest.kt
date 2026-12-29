package com.prashna.app

import com.prashna.app.core.validation.Validators
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {

    @Test
    fun `accepts valid institutional email syntax matching allowed hint`() {
        assertTrue(Validators.validateCollegeEmail("arjun.mehta@campus.ac.in").isValid)
        assertTrue(Validators.validateCollegeEmail("faculty.rao@university.edu").isValid)
    }

    @Test
    fun `rejects non-institutional consumer domain`() {
        assertFalse(Validators.validateCollegeEmail("student@gmail.com").isValid)
    }

    @Test
    fun `validates 6-digit verification codes only`() {
        assertTrue(Validators.validateVerificationCode("482910").isValid)
        assertFalse(Validators.validateVerificationCode("4829").isValid)
        assertFalse(Validators.validateVerificationCode("48ab10").isValid)
    }

    @Test
    fun `validates department length bounds`() {
        assertTrue(Validators.validateDepartment("Computer Science").isValid)
        assertFalse(Validators.validateDepartment("   ").isValid)
    }
}
