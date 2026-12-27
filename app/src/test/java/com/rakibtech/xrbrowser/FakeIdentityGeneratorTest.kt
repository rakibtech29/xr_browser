package com.rakibtech.xrbrowser

import com.rakibtech.xrbrowser.ui.screens.FakeIdentityGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

class FakeIdentityGeneratorTest {

    @Test
    fun `password is 6 to 8 characters with a letter and a digit`() {
        val random = Random(42)
        repeat(500) {
            val password = FakeIdentityGenerator.randomPassword(random)
            assertTrue("length of $password", password.length in 6..8)
            assertTrue("letter in $password", password.any { it.isLetter() })
            assertTrue("digit in $password", password.any { it.isDigit() })
            assertTrue("only letters and digits in $password", password.all { it.isLetterOrDigit() })
        }
    }

    @Test
    fun `date of birth is a real date for an adult aged 18 to 41`() {
        val random = Random(7)
        val today = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 28, 12, 0, 0) }
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false }
        repeat(500) {
            val text = FakeIdentityGenerator.randomDateOfBirth(random, today)
            val birth = Calendar.getInstance().apply { time = format.parse(text)!! }
            val oldestAllowed = (today.clone() as Calendar).apply { add(Calendar.YEAR, -41) }
            val youngestAllowed = (today.clone() as Calendar).apply { add(Calendar.YEAR, -18) }
            assertTrue("$text is at least 18", birth.before(youngestAllowed))
            assertTrue("$text is under 41", birth.after(oldestAllowed))
        }
    }

    @Test
    fun `identity has names, a gender and a file entry with every field`() {
        val identity = FakeIdentityGenerator.generate(Random(3))
        assertTrue(identity.firstName.isNotBlank())
        assertTrue(identity.lastName.isNotBlank())
        assertTrue(identity.gender == "Male" || identity.gender == "Female")
        val entry = identity.toFileEntry()
        listOf(identity.firstName, identity.lastName, identity.gender, identity.dateOfBirth, identity.password)
            .forEach { assertTrue("$it in entry", entry.contains(it)) }
        assertEquals(6, entry.trim().lines().size)
    }
}
