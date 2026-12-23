package com.callagent.host.contacts

import android.icu.text.AlphabeticIndex
import android.icu.text.Collator
import java.util.Locale

/** One contact with its distinct phone numbers, filed under an index letter. */
data class ContactPerson(
    val contactId: Long,
    val name: String,
    /** "A" to "Z", or "#" for names that start with a digit or symbol. */
    val label: String,
    val numbers: List<ContactEntry>
)

/** People under one index letter, in name order. */
data class ContactSection(val label: String, val people: List<ContactPerson>)

/**
 * Turns Contacts Provider rows into the phone book the dialer and the new
 * message screen show: one entry per contact, sorted by name, under A to Z
 * like a phone app. Chinese names sort and file by pinyin (张三 under Z),
 * whatever the device language, because Madoka's own text is Chinese.
 */
object ContactDirectory {
    const val OTHER = "#"

    private val locale: Locale = Locale.SIMPLIFIED_CHINESE
    private val index: AlphabeticIndex.ImmutableIndex<Any> by lazy {
        AlphabeticIndex<Any>(locale).addLabels(Locale.ENGLISH).buildImmutableIndex()
    }
    private val collator: Collator by lazy { Collator.getInstance(locale).apply { strength = Collator.SECONDARY } }

    /** The index letter for [name]: its pinyin or Latin initial, else [OTHER]. */
    fun label(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return OTHER
        val bucket = synchronized(index) { index.getBucket(index.getBucketIndex(trimmed)) }
        val text = bucket?.label.orEmpty()
        return if (bucket?.labelType == AlphabeticIndex.Bucket.LabelType.NORMAL &&
            text.length == 1 && text[0] in 'A'..'Z') text else OTHER
    }

    /** Groups rows by contact, drops repeated numbers and sorts A to Z, with [OTHER] last. */
    fun people(entries: List<ContactEntry>): List<ContactPerson> {
        val people = entries.groupBy { it.contactId }.values.map { rows ->
            val numbers = rows.distinctBy { digits(it.normalizedNumber ?: it.number).ifEmpty { it.number } }
            NameKeys.prepare(rows.first().name)
            ContactPerson(rows.first().contactId, rows.first().name, label(rows.first().name), numbers)
        }
        return people.sortedWith(Comparator { a, b ->
            val byLabel = labelRank(a.label).compareTo(labelRank(b.label))
            if (byLabel != 0) return@Comparator byLabel
            val byName = synchronized(collator) { collator.compare(a.name, b.name) }
            if (byName != 0) byName else a.contactId.compareTo(b.contactId)
        })
    }

    /**
     * People matching [query], keeping only the matching numbers when the
     * query is a number. A blank query keeps everyone. Letters also find a
     * name by its pinyin, and digits by the dial pad keys that spell it.
     */
    fun filter(people: List<ContactPerson>, query: String): List<ContactPerson> {
        val needle = query.trim()
        if (needle.isEmpty()) return people
        return people.mapNotNull { person ->
            if (nameMatches(person.name, needle)) return@mapNotNull person
            val numbers = person.numbers.filter { HostContactsRepository.matches(it, needle) }
            if (numbers.isEmpty()) null else person.copy(numbers = numbers)
        }
    }

    /** By its characters, its pinyin, or the dial pad keys that spell it. */
    fun nameMatches(name: String, query: String): Boolean = name.contains(query, ignoreCase = true) ||
        NameKeys.matchesLetters(name, query) || NameKeys.matchesDialPad(name, query)

    /** Consecutive people under the same letter; [people] is already in [people] order. */
    fun sections(people: List<ContactPerson>): List<ContactSection> {
        val sections = ArrayList<ContactSection>()
        var label: String? = null
        var members = ArrayList<ContactPerson>()
        people.forEach { person ->
            if (person.label != label) {
                label?.let { sections += ContactSection(it, members) }
                label = person.label
                members = ArrayList()
            }
            members += person
        }
        label?.let { sections += ContactSection(it, members) }
        return sections
    }

    internal fun digits(value: String): String = value.filter(Char::isDigit)

    private fun labelRank(label: String): Int = when {
        label == OTHER -> 100
        label.length == 1 && label[0] in 'A'..'Z' -> label[0] - 'A'
        else -> 50
    }
}

/**
 * Whose number is whose, for a list that asks for every row. Comparing digits
 * makes "+86 138…" and "138…" agree: a national number is the end of its
 * international form, so the last seven digits narrow it to a few.
 */
class SavedNumbers(val people: List<ContactPerson>) {
    private class Saved(val digits: String, val name: String)

    private val short = HashMap<String, String>()
    private val byEnding = HashMap<String, ArrayList<Saved>>()

    init {
        people.forEach { person ->
            person.numbers.flatMap { listOfNotNull(it.normalizedNumber, it.number) }.map(ContactDirectory::digits).distinct().forEach { number ->
                when {
                    number.isEmpty() -> Unit
                    number.length < ENDING -> short.getOrPut(number) { person.name }
                    else -> byEnding.getOrPut(number.takeLast(ENDING)) { ArrayList(1) } += Saved(number, person.name)
                }
            }
        }
    }

    fun nameFor(number: String): String? {
        val wanted = ContactDirectory.digits(number)
        return when {
            wanted.length < 3 -> null
            wanted.length < ENDING -> short[wanted]
            else -> byEnding[wanted.takeLast(ENDING)]?.firstOrNull { it.digits.endsWith(wanted) || wanted.endsWith(it.digits) }?.name
        }
    }

    /** A typed recipient that already names one saved number exactly. */
    fun has(value: String): Boolean = nameFor(value) != null

    private companion object {
        /** Shorter ones are service numbers and match only themselves. */
        const val ENDING = 7
    }
}
