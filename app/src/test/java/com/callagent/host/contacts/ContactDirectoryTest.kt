package com.callagent.host.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContactDirectoryTest {
    private var nextId = 1L

    private fun entry(contactId: Long, name: String, number: String, normalized: String? = null) =
        ContactEntry(id = nextId++, contactId = contactId, name = name, number = number, normalizedNumber = normalized)

    @Test
    fun chineseNamesFileByPinyinAndOthersByInitial() {
        assertEquals("Z", ContactDirectory.label("张三"))
        assertEquals("L", ContactDirectory.label("李四"))
        assertEquals("A", ContactDirectory.label("阿明"))
        assertEquals("B", ContactDirectory.label("bob"))
        assertEquals(ContactDirectory.OTHER, ContactDirectory.label("10086"))
        assertEquals(ContactDirectory.OTHER, ContactDirectory.label("  "))
    }

    @Test
    fun peopleAreOneRowPerContactSortedByLetterWithOthersLast() {
        val people = ContactDirectory.people(listOf(
            entry(1, "张三", "138 0013 8000", "+8613800138000"),
            entry(1, "张三", "+86 138-0013-8000", "+8613800138000"),
            entry(1, "张三", "010 1234 5678"),
            entry(2, "10086", "10086"),
            entry(3, "Alice", "555 0100"),
            entry(4, "李四", "139 0000 0000"),
        ))

        assertEquals(listOf("Alice", "李四", "张三", "10086"), people.map { it.name })
        assertEquals(listOf("A", "L", "Z", ContactDirectory.OTHER), people.map { it.label })
        // The same number written twice is offered once.
        assertEquals(2, people.first { it.contactId == 1L }.numbers.size)
        assertEquals(listOf("A", "L", "Z", ContactDirectory.OTHER),
            ContactDirectory.sections(people).map { it.label })
    }

    @Test
    fun numberQueryKeepsOnlyMatchingNumbersAndNameQueryKeepsAll() {
        val people = ContactDirectory.people(listOf(
            entry(1, "张三", "138 0013 8000"),
            entry(1, "张三", "010 1234 5678"),
            entry(2, "李四", "139 0000 0000"),
        ))

        val byNumber = ContactDirectory.filter(people, "1234")
        assertEquals(listOf("张三"), byNumber.map { it.name })
        assertEquals(listOf("010 1234 5678"), byNumber.single().numbers.map { it.number })

        val byName = ContactDirectory.filter(people, "张")
        assertEquals(2, byName.single().numbers.size)
        assertEquals(people, ContactDirectory.filter(people, "  "))
        assertTrue(ContactDirectory.filter(people, "王五").isEmpty())
    }

    @Test
    fun savedNumbersMatchAcrossNationalAndInternationalForms() {
        val people = ContactDirectory.people(listOf(entry(1, "张三", "138 0013 8000", "+8613800138000")))

        val saved = SavedNumbers(people)
        assertEquals("张三", saved.nameFor("+86 13800138000"))
        assertEquals("张三", saved.nameFor("13800138000"))
        assertNull(saved.nameFor("13900000000"))
        assertNull(saved.nameFor("00"))
        assertTrue(saved.has("138 0013 8000"))
        assertFalse(saved.has("张三"))
    }

    /** The index answers what looking through everyone would. */
    @Test
    fun savedNumbersAgreeWithLookingThroughEveryone() {
        val random = java.util.Random(7)
        fun number() = buildString { repeat(3 + random.nextInt(10)) { append(random.nextInt(2)) } }
        val people = ContactDirectory.people(List(300) { entry(it.toLong(), "P$it", number(), if (random.nextBoolean()) "+86${number()}" else null) })
        val saved = SavedNumbers(people)
        fun agree(a: String, b: String) = a == b || minOf(a.length, b.length) >= 7 && (a.endsWith(b) || b.endsWith(a))
        repeat(2000) {
            val wanted = if (random.nextBoolean()) number() else "86${number()}"
            val expected = people.firstOrNull { person -> person.numbers.any { entry ->
                listOfNotNull(entry.normalizedNumber, entry.number).any { agree(wanted, it.filter(Char::isDigit)) } } }?.name
            assertEquals(wanted, expected, saved.nameFor(wanted))
        }
    }
}
