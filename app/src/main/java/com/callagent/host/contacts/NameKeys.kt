package com.callagent.host.contacts

import android.icu.text.Transliterator
import android.os.Build
import androidx.annotation.RequiresApi
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * What a contact's name can be found by besides its own characters: the
 * syllables of its pinyin ("张三丰" as zhang, san, feng) or the words of a
 * Latin name, each also as the keys that spell it on a dial pad.
 *
 * A query matches when it can be cut into beginnings of consecutive syllables:
 * "zsf", "zhangs", "sanf" and, on the dial pad, 973 all find 张三丰.
 */
object NameKeys {
    private class Keys(val letters: List<String>, val digits: List<String>)

    private val cache = ConcurrentHashMap<String, Keys>()
    private val syllables = ConcurrentHashMap<Char, String>()

    /** Android has the Han to Latin rules from 10 on; before that only the initial is known. */
    @RequiresApi(29)
    private object HanToLatin {
        private val rules: Transliterator? by lazy { runCatching { Transliterator.getInstance("Han-Latin; Lower") }.getOrNull() }

        fun spell(char: Char): String? = rules?.let { synchronized(it) { it.transliterate(char.toString()) } }
    }

    /** Works out [name]'s keys ahead of the first search, off the main thread. */
    fun prepare(name: String) { keys(name) }

    fun matchesLetters(name: String, query: String): Boolean {
        val wanted = query.filterNot(Char::isWhitespace).lowercase()
        if (wanted.isEmpty() || !wanted.all { it in 'a'..'z' }) return false
        return matches(keys(name).letters, wanted)
    }

    /** [digits] typed on a dial pad; 0 and 1 spell nothing. */
    fun matchesDialPad(name: String, digits: String): Boolean {
        if (digits.isEmpty() || !digits.all { it in '2'..'9' }) return false
        return matches(keys(name).digits, digits)
    }

    private fun matches(parts: List<String>, query: String): Boolean =
        parts.indices.any { from(parts, it, query, 0) }

    private fun from(parts: List<String>, part: Int, query: String, at: Int): Boolean {
        if (at == query.length) return true
        if (part == parts.size) return false
        val word = parts[part]
        var length = 0
        while (length < word.length && at + length < query.length && same(word[length], query[at + length])) length++
        // The longest beginning first; a shorter one leaves letters for the next syllable.
        while (length > 0) {
            if (from(parts, part + 1, query, at + length)) return true
            length--
        }
        return false
    }

    /** ü is kept as v, the way Chinese keyboards spell 吕 "lv"; "lu" finds it too. */
    private fun same(spelled: Char, typed: Char) = spelled == typed || spelled == 'v' && typed == 'u'

    private fun keys(name: String): Keys = cache.getOrPut(name) {
        val letters = split(name)
        Keys(letters, letters.map { word -> word.map(::key).joinToString("") })
    }

    private fun split(name: String): List<String> {
        val parts = ArrayList<String>()
        val word = StringBuilder()
        fun flush() { if (word.isNotEmpty()) { parts += word.toString(); word.clear() } }
        for (char in name) {
            when {
                char in 'a'..'z' || char in 'A'..'Z' -> word.append(char.lowercaseChar())
                Character.UnicodeScript.of(char.code) == Character.UnicodeScript.HAN -> {
                    flush()
                    syllable(char).takeIf(String::isNotEmpty)?.let(parts::add)
                }
                else -> flush()
            }
        }
        flush()
        return parts
    }

    private fun syllable(char: Char): String = syllables.getOrPut(char) {
        val latin = if (Build.VERSION.SDK_INT >= 29) HanToLatin.spell(char) else null
        val spelled = latin?.let { Normalizer.normalize(it, Normalizer.Form.NFD).replace("u\u0308", "v") }
            ?.filter { it in 'a'..'z' }.orEmpty()
        spelled.ifEmpty { ContactDirectory.label(char.toString()).takeIf { it != ContactDirectory.OTHER }?.lowercase().orEmpty() }
    }

    private fun key(letter: Char): Char = when (letter) {
        in 'a'..'c' -> '2'
        in 'd'..'f' -> '3'
        in 'g'..'i' -> '4'
        in 'j'..'l' -> '5'
        in 'm'..'o' -> '6'
        in 'p'..'s' -> '7'
        in 't'..'v' -> '8'
        else -> '9'
    }
}
