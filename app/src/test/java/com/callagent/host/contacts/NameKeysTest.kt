package com.callagent.host.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NameKeysTest {
    private val people = ContactDirectory.people(listOf("张三丰", "陈晓东", "Alice Wang", "安然").mapIndexed { index, name ->
        ContactEntry(index.toLong(), index.toLong(), name, "138 0013 800$index", "+861380013800$index")
    })

    private fun found(query: String) = ContactDirectory.filter(people, query).map { it.name }

    @Test
    @Config(sdk = [28, 34])
    fun initialsFindAChineseNameOnEveryAndroidVersion() {
        assertEquals(listOf("张三丰"), found("zsf"))
        assertEquals("on the dial pad too", listOf("张三丰"), found("973"))
        assertEquals(listOf("陈晓东"), found("cxd"))
    }

    @Test
    fun fullAndPartialPinyinFindTheName() {
        listOf("zhang", "zhangsanfeng", "zhang san", "zhsf", "sanf", "ZSF").forEach { assertEquals(it, listOf("张三丰"), found(it)) }
        assertTrue(NameKeys.matchesLetters("吕布", "lv") && NameKeys.matchesLetters("吕布", "lu"))
        assertFalse("syllables keep their order", NameKeys.matchesLetters("张三丰", "sz"))
        assertFalse("a syllable is found from its beginning", NameKeys.matchesLetters("张三丰", "ang"))
    }

    /** Every way of cutting the query used to be tried again for every syllable. */
    @Test
    fun aLongRepetitiveNameIsSearchedQuickly() {
        val name = List(40) { "aaaa" }.joinToString(" ")
        // Bounded here rather than by JUnit, whose timeout starts Robolectric on a thread of its own.
        val found = java.util.concurrent.CompletableFuture.supplyAsync {
            listOf(NameKeys.matchesLetters(name, "a".repeat(60) + "b"), NameKeys.matchesDialPad(name, "2".repeat(60) + "3"),
                NameKeys.matchesLetters(name, "a".repeat(60)))
        }.get(10, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals(listOf(false, false, true), found)
        assertTrue("one letter of each word", NameKeys.matchesLetters("Anna Ann Bob", "aab"))
        assertFalse("no word is left out", NameKeys.matchesLetters("Anna Carl Bob", "ab"))
    }

    /** Rare characters take two chars in a string; Android knows how to read some of them. */
    @Test
    fun aRareCharacterIsReadLikeAnyOther() {
        assertTrue(NameKeys.matchesLetters("\uD840\uDC00\u91CE", "heye"))
        assertTrue("one it cannot read is passed over", NameKeys.matchesLetters("\uD842\uDFB7\u91CE", "ye"))
    }

    @Test
    fun charactersWordsAndNumbersStillFindPeople() {
        assertEquals(listOf("张三丰"), found("三丰"))
        assertEquals(listOf("Alice Wang"), found("wang"))
        assertEquals(listOf("Alice Wang"), found("aw"))
        assertEquals(listOf("Alice Wang"), found("8002"))
        assertEquals("spelled on the dial pad", listOf("Alice Wang"), found("25423"))
        assertEquals(emptyList<String>(), found("qqq"))
    }
}
