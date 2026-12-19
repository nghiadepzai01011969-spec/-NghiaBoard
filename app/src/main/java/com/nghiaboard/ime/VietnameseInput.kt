package com.nghiaboard.ime

object VietnameseInput {

    private val vowelTable: Map<Char, CharArray> = mapOf(
        'a' to charArrayOf('a', 'á', 'à', 'ả', 'ã', 'ạ'),
        'ă' to charArrayOf('ă', 'ắ', 'ằ', 'ẳ', 'ẵ', 'ặ'),
        'â' to charArrayOf('â', 'ấ', 'ầ', 'ẩ', 'ẫ', 'ậ'),
        'e' to charArrayOf('e', 'é', 'è', 'ẻ', 'ẽ', 'ẹ'),
        'ê' to charArrayOf('ê', 'ế', 'ề', 'ể', 'ễ', 'ệ'),
        'i' to charArrayOf('i', 'í', 'ì', 'ỉ', 'ĩ', 'ị'),
        'o' to charArrayOf('o', 'ó', 'ò', 'ỏ', 'õ', 'ọ'),
        'ô' to charArrayOf('ô', 'ố', 'ồ', 'ổ', 'ỗ', 'ộ'),
        'ơ' to charArrayOf('ơ', 'ớ', 'ờ', 'ở', 'ỡ', 'ợ'),
        'u' to charArrayOf('u', 'ú', 'ù', 'ủ', 'ũ', 'ụ'),
        'ư' to charArrayOf('ư', 'ứ', 'ừ', 'ử', 'ữ', 'ự'),
        'y' to charArrayOf('y', 'ý', 'ỳ', 'ỷ', 'ỹ', 'ỵ')
    )

    private val charToBaseAndTone: Map<Char, Pair<Char, Int>> = buildMap {
        for ((base, arr) in vowelTable) {
            for (tone in arr.indices) {
                put(arr[tone], base to tone)
            }
        }
    }

    private fun getBase(c: Char): Char? = charToBaseAndTone[c.lowercaseChar()]?.first
    private fun getTone(c: Char): Int = charToBaseAndTone[c.lowercaseChar()]?.second ?: 0
    private fun isVowel(c: Char): Boolean = getBase(c) != null

    private fun applyCase(target: Char, isUpper: Boolean): Char =
        if (isUpper) target.uppercaseChar() else target

    private fun withTone(base: Char, tone: Int, isUpper: Boolean): Char {
        val arr = vowelTable[base.lowercaseChar()] ?: return applyCase(base, isUpper)
        return applyCase(arr[tone.coerceIn(0, 5)], isUpper)
    }

    // ---- TELEX ----
    private fun telexTone(k: Char): Int = when (k.lowercaseChar()) {
        's' -> 1; 'f' -> 2; 'r' -> 3; 'x' -> 4; 'j' -> 5; 'z' -> 0
        else -> -1
    }

    fun processTelex(word: String, key: Char): String {
        if (word.isEmpty()) {
            return if (key.lowercaseChar() == 'w') {
                applyCase('ư', key.isUpperCase()).toString()
            } else key.toString()
        }
        val lk = key.lowercaseChar()
        if (lk == 'd') {
            val res = toggleD(word, key)
            if (res != null) return res
        }
        if (lk == 'a' || lk == 'e' || lk == 'o') {
            val targetHat = when (lk) { 'a' -> 'â'; 'e' -> 'ê'; else -> 'ô' }
            val idx = word.indexOfLast { getBase(it) == lk || getBase(it) == targetHat }
            if (idx >= 0) {
                val ch = word[idx]
                val b = getBase(ch)!!
                val t = getTone(ch)
                val sb = StringBuilder(word)
                return if (b == lk) {
                    sb.setCharAt(idx, withTone(targetHat, t, ch.isUpperCase()))
                    normalizeTonePosition(sb.toString())
                } else {
                    sb.setCharAt(idx, withTone(lk, t, ch.isUpperCase()))
                    sb.append(key)
                    normalizeTonePosition(sb.toString())
                }
            }
        }
        if (lk == 'w') {
            val horn = toggleHornBreve(word, key, allowBreve = true, allowHorn = true)
            if (horn != null) return horn
        }
        val tone = telexTone(lk)
        if (tone >= 0) {
            val res = applyOrToggleTone(word, tone, key)
            if (res != null) return res
        }
        return normalizeTonePosition(word + key)
    }

    // ---- VNI / VIỆT NAM PC (number keys 1-9, 0) ----
    fun isVniModifier(c: Char): Boolean = c in '0'..'9'

    fun processVni(word: String, key: Char): String {
        if (word.isEmpty()) return key.toString()
        return when (key) {
            '1' -> applyOrToggleTone(word, 1, key) ?: (word + key)
            '2' -> applyOrToggleTone(word, 2, key) ?: (word + key)
            '3' -> applyOrToggleTone(word, 3, key) ?: (word + key)
            '4' -> applyOrToggleTone(word, 4, key) ?: (word + key)
            '5' -> applyOrToggleTone(word, 5, key) ?: (word + key)
            '0' -> applyOrToggleTone(word, 0, key) ?: (word + key)
            '6' -> { // circumflex ^ on a/e/o
                val idx = word.indexOfLast {
                    val b = getBase(it)
                    b == 'a' || b == 'â' || b == 'e' || b == 'ê' || b == 'o' || b == 'ô'
                }
                if (idx >= 0) {
                    val ch = word[idx]
                    val b = getBase(ch)!!
                    val t = getTone(ch)
                    val sb = StringBuilder(word)
                    val mapped = when (b) {
                        'a' -> 'â'; 'e' -> 'ê'; 'o' -> 'ô'
                        else -> null
                    }
                    if (mapped != null) {
                        sb.setCharAt(idx, withTone(mapped, t, ch.isUpperCase()))
                        normalizeTonePosition(sb.toString())
                    } else {
                        val plain = when (b) { 'â' -> 'a'; 'ê' -> 'e'; else -> 'o' }
                        sb.setCharAt(idx, withTone(plain, t, ch.isUpperCase()))
                        sb.append(key)
                        normalizeTonePosition(sb.toString())
                    }
                } else word + key
            }
            '7' -> toggleHornBreve(word, key, allowBreve = false, allowHorn = true) ?: (word + key)
            '8' -> toggleHornBreve(word, key, allowBreve = true, allowHorn = false) ?: (word + key)
            '9' -> toggleD(word, key) ?: (word + key)
            else -> normalizeTonePosition(word + key)
        }
    }

    private fun toggleD(word: String, key: Char): String? {
        val idx = word.indexOfLast { it.lowercaseChar() == 'd' || it.lowercaseChar() == 'đ' }
        if (idx >= 0 && (idx == 0 || idx == word.length - 1)) {
            val ch = word[idx]
            val sb = StringBuilder(word)
            return if (ch.lowercaseChar() == 'd') {
                sb.setCharAt(idx, applyCase('đ', ch.isUpperCase()))
                sb.toString()
            } else {
                sb.setCharAt(idx, applyCase('d', ch.isUpperCase()))
                sb.append(key)
                sb.toString()
            }
        }
        return null
    }

    private fun toggleHornBreve(word: String, key: Char, allowBreve: Boolean, allowHorn: Boolean): String? {
        val chars = word.toCharArray()
        if (allowHorn) {
            val vowelIndices = chars.indices.filter { isVowel(chars[it]) }
            for (i in 0 until vowelIndices.size - 1) {
                val i1 = vowelIndices[i]
                val i2 = vowelIndices[i + 1]
                if (i2 == i1 + 1) {
                    val b1 = getBase(chars[i1])
                    val b2 = getBase(chars[i2])
                    if ((b1 == 'u' || b1 == 'ư') && (b2 == 'o' || b2 == 'ơ')) {
                        val t1 = getTone(chars[i1])
                        val t2 = getTone(chars[i2])
                        return if (b1 == 'ư' && b2 == 'ơ') {
                            chars[i1] = withTone('u', t1, chars[i1].isUpperCase())
                            chars[i2] = withTone('o', t2, chars[i2].isUpperCase())
                            normalizeTonePosition(String(chars) + key)
                        } else {
                            chars[i1] = withTone('ư', t1, chars[i1].isUpperCase())
                            chars[i2] = withTone('ơ', t2, chars[i2].isUpperCase())
                            normalizeTonePosition(String(chars))
                        }
                    }
                }
            }
        }
        val idx = word.indexOfLast { ch ->
            val b = getBase(ch)
            (allowBreve && (b == 'a' || b == 'ă')) || (allowHorn && (b == 'o' || b == 'ơ' || b == 'u' || b == 'ư'))
        }
        if (idx >= 0) {
            val ch = word[idx]
            val b = getBase(ch)!!
            val isQu = (b == 'u' && idx > 0 && word[idx - 1].lowercaseChar() == 'q')
            if (!isQu) {
                val t = getTone(ch)
                val sb = StringBuilder(word)
                val replacement = when (b) {
                    'a' -> 'ă'; 'o' -> 'ơ'; 'u' -> 'ư'
                    else -> null
                }
                return if (replacement != null) {
                    sb.setCharAt(idx, withTone(replacement, t, ch.isUpperCase()))
                    normalizeTonePosition(sb.toString())
                } else {
                    val plain = when (b) { 'ă' -> 'a'; 'ơ' -> 'o'; else -> 'u' }
                    sb.setCharAt(idx, withTone(plain, t, ch.isUpperCase()))
                    sb.append(key)
                    normalizeTonePosition(sb.toString())
                }
            }
        }
        return null
    }

    private fun applyOrToggleTone(word: String, newTone: Int, key: Char): String? {
        val vowelIndices = findEffectiveVowelIndices(word)
        if (vowelIndices.isEmpty()) return null
        var existingTone = 0
        for (vi in vowelIndices) {
            val t = getTone(word[vi])
            if (t != 0) { existingTone = t; break }
        }
        if (newTone == 0) {
            return if (existingTone == 0) word + key else applyToneToWord(word, 0)
        }
        if (existingTone == newTone) {
            return applyToneToWord(word, 0) + key
        }
        return applyToneToWord(word, newTone)
    }

    private fun findEffectiveVowelIndices(word: String): List<Int> {
        val all = word.indices.filter { isVowel(word[it]) }.toMutableList()
        if (all.size >= 2) {
            val first = all[0]
            if (getBase(word[first]) == 'u' && first > 0 && word[first - 1].lowercaseChar() == 'q') {
                all.removeAt(0)
            } else if (getBase(word[first]) == 'i' && first > 0 && word[first - 1].lowercaseChar() == 'g') {
                all.removeAt(0)
            }
        }
        return all
    }

    private fun chooseTonePosition(word: String, vowelIndices: List<Int>): Int {
        if (vowelIndices.size == 1) return vowelIndices[0]
        for (vi in vowelIndices) {
            val b = getBase(word[vi])
            if (b == 'ê' || b == 'ơ') return vi
        }
        val modified = vowelIndices.filter {
            val b = getBase(word[it])
            b == 'â' || b == 'ă' || b == 'ô' || b == 'ư'
        }
        if (modified.size == 1) return modified[0]
        if (modified.size >= 2) return modified.last()
        if (vowelIndices.size >= 3) return vowelIndices[1]
        val i0 = vowelIndices[0]
        val i1 = vowelIndices[1]
        val b0 = getBase(word[i0])
        val b1 = getBase(word[i1])
        if (i1 < word.length - 1) return i1
        if ((b0 == 'o' && (b1 == 'a' || b1 == 'e')) || (b0 == 'u' && b1 == 'y')) return i1
        return i0
    }

    private fun applyToneToWord(word: String, tone: Int): String {
        val vowelIndices = findEffectiveVowelIndices(word)
        if (vowelIndices.isEmpty()) return word
        val chars = word.toCharArray()
        for (i in chars.indices) {
            val b = getBase(chars[i])
            if (b != null) chars[i] = withTone(b, 0, chars[i].isUpperCase())
        }
        if (tone != 0) {
            val targetIdx = chooseTonePosition(String(chars), vowelIndices)
            val b = getBase(chars[targetIdx])
            if (b != null) chars[targetIdx] = withTone(b, tone, chars[targetIdx].isUpperCase())
        }
        return String(chars)
    }

    private fun normalizeTonePosition(word: String): String {
        var existingTone = 0
        for (c in word) {
            val t = getTone(c)
            if (t != 0) { existingTone = t; break }
        }
        if (existingTone == 0) return word
        return applyToneToWord(word, existingTone)
    }
}
