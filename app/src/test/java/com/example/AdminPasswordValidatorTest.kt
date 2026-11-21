package com.example

import com.example.util.AdminPasswordValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminPasswordValidatorTest {

    @Test
    fun testValidPasswords() {
        val validList = listOf(
            "Admin@123",    // 9 chars, letter+digit+special
            "Pass#2026",    // 9 chars
            "A1!bcdef",     // 8 chars (min length)
            "Abcd1234#\$%^" // 12 chars (max length)
        )
        for (p in validList) {
            val (valid, err) = AdminPasswordValidator.validate(p)
            assertTrue("Expected '$p' to be valid, but got error: $err", valid)
        }
    }

    @Test
    fun testTooShortPassword() {
        val (valid, err) = AdminPasswordValidator.validate("A1!bcde") // 7 chars
        assertFalse(valid)
        assertTrue(err?.contains("৮") == true)
    }

    @Test
    fun testTooLongPassword() {
        val (valid, err) = AdminPasswordValidator.validate("A1!bcdef12345") // 13 chars
        assertFalse(valid)
        assertTrue(err?.contains("১২") == true)
    }

    @Test
    fun testMissingLetter() {
        val (valid, err) = AdminPasswordValidator.validate("12345678#@")
        assertFalse(valid)
        assertTrue(err?.contains("বর্ণ") == true || err?.contains("Alphabet") == true)
    }

    @Test
    fun testMissingDigit() {
        val (valid, err) = AdminPasswordValidator.validate("Abcdefgh@#")
        assertFalse(valid)
        assertTrue(err?.contains("সংখ্যা") == true || err?.contains("Number") == true)
    }

    @Test
    fun testMissingSpecialChar() {
        val (valid, err) = AdminPasswordValidator.validate("Abcdefgh12")
        assertFalse(valid)
        assertTrue(err?.contains("স্পেশাল") == true || err?.contains("Special") == true)
    }

    @Test
    fun testPasswordHashingAndVerification() {
        val plain = "Admin@123"
        val hash1 = com.example.data.repository.MessRepository.hashAdminPassword(plain)
        val hash2 = com.example.data.repository.MessRepository.hashAdminPassword(plain)
        assertTrue("Hash should not be empty", hash1.isNotBlank())
        assertTrue(
            "Hash should use salted PBKDF2 format",
            hash1.startsWith("pbkdf2_sha256$") || hash1.startsWith("pbkdf2_sha1$")
        )
        assertTrue("Random salts should yield distinct hashes", hash1 != hash2)

        // Exact match should pass
        assertTrue(com.example.data.repository.MessRepository.verifyPasswordHash(plain, hash1))
        assertTrue(com.example.data.repository.MessRepository.verifyPasswordHash(plain, hash2))

        // Wrong password should fail
        assertFalse(com.example.data.repository.MessRepository.verifyPasswordHash("WrongPass@99", hash1))

        // Legacy unsalted SHA-256 hex compatibility
        val legacyHash = java.security.MessageDigest.getInstance("SHA-256")
            .digest(plain.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertTrue(com.example.data.repository.MessRepository.verifyPasswordHash(plain, legacyHash))
        assertFalse(com.example.data.repository.MessRepository.verifyPasswordHash("WrongPass@99", legacyHash))

        // Blank stored password must strictly fail (never allow unassigned password access)
        assertFalse(com.example.data.repository.MessRepository.verifyPasswordHash(plain, ""))
        assertFalse(com.example.data.repository.MessRepository.verifyPasswordHash("", hash1))
        assertFalse(com.example.data.repository.MessRepository.verifyPasswordHash("", ""))
    }

    @Test
    fun testComputeSessionDigest() {
        val hash = com.example.data.repository.MessRepository.hashAdminPassword("Admin@123")
        val digestUid1 = com.example.data.repository.MessRepository.computeSessionDigest("uid_1", hash)
        val digestUid2 = com.example.data.repository.MessRepository.computeSessionDigest("uid_2", hash)

        assertEquals("Session digest should be 64-char SHA-256 hex", 64, digestUid1.length)
        assertTrue("Session digest must differ from stored password hash", digestUid1 != hash)
        assertTrue("Session digest must be bound to UID", digestUid1 != digestUid2)
        assertEquals("", com.example.data.repository.MessRepository.computeSessionDigest("", hash))
        assertEquals("", com.example.data.repository.MessRepository.computeSessionDigest("uid_1", ""))
    }
}

