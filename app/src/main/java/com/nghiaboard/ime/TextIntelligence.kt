package com.nghiaboard.ime

data class ExtractedEntity(
    val type: String, // "SĐT", "Email", "Link", "Địa chỉ", "Mã OTP"
    val value: String
)

object TextIntelligence {

    // 90+ Vietnamese Shorthand / Teencode Pack (user-editable!)
    val defaultVietnameseShortcuts: LinkedHashMap<String, String> = linkedMapOf(
        "ko" to "không",
        "k" to "không",
        "kh" to "không",
        "hk" to "không",
        "dc" to "được",
        "đc" to "được",
        "dk" to "được",
        "đk" to "đăng ký",
        "bt" to "bình thường",
        "bth" to "bình thường",
        "mn" to "mọi người",
        "mng" to "mọi người",
        "ntn" to "như thế nào",
        "sao" to "sao vậy",
        "vs" to "với",
        "cx" to "cũng",
        "cg" to "cũng",
        "j" to "gì",
        "gi" to "gì",
        "đag" to "đang",
        "đg" to "đang",
        "ng" to "người",
        "ngta" to "người ta",
        "nta" to "người ta",
        "bn" to "bao nhiêu",
        "bnhiu" to "bao nhiêu",
        "bh" to "bao giờ",
        "bjo" to "bây giờ",
        "h" to "giờ",
        "r" to "rồi",
        "rùi" to "rồi",
        "trc" to "trước",
        "sau" to "sau đó",
        "t" to "tôi",
        "mk" to "mình",
        "mik" to "mình",
        "m" to "mày",
        "b" to "bạn",
        "a" to "anh",
        "e" to "em",
        "c" to "chị",
        "ny" to "người yêu",
        "nyc" to "người yêu cũ",
        "ck" to "chồng",
        "vk" to "vợ",
        "uk" to "ừ",
        "uh" to "ừ",
        "uhm" to "ừm",
        "ok" to "oke nha",
        "oke" to "ok luôn",
        "ib" to "nhắn tin",
        "rep" to "trả lời",
        "cmt" to "bình luận",
        "đt" to "điện thoại",
        "sđt" to "số điện thoại",
        "sdt" to "số điện thoại",
        "stk" to "số tài khoản",
        "đchi" to "địa chỉ",
        "kb" to "kết bạn",
        "nc" to "nói chuyện",
        "nch" to "nói chuyện",
        "nt" to "nhắn tin",
        "cty" to "công ty",
        "sv" to "sinh viên",
        "hs" to "học sinh",
        "gv" to "giáo viên",
        "sp" to "sản phẩm",
        "sl" to "số lượng",
        "tks" to "cảm ơn",
        "tk" to "tài khoản",
        "mkh" to "mật khẩu",
        "xl" to "xin lỗi",
        "sr" to "xin lỗi",
        "hpbd" to "chúc mừng sinh nhật",
        "cmsn" to "chúc mừng sinh nhật",
        "g9" to "ngủ ngon",
        "nn" to "ngủ ngon",
        "hnay" to "hôm nay",
        "hn" to "hôm nay",
        "hqua" to "hôm qua",
        "hq" to "hôm qua",
        "nmai" to "ngày mai",
        "t2" to "thứ hai",
        "t3" to "thứ ba",
        "t4" to "thứ tư",
        "t5" to "thứ năm",
        "t6" to "thứ sáu",
        "t7" to "thứ bảy",
        "cn" to "chủ nhật",
        "ms" to "mới",
        "nx" to "nữa",
        "đb" to "đặc biệt",
        "qtam" to "quan tâm",
        "qtrong" to "quan trọng",
        "đgnh" to "đúng rồi",
        "chx" to "chưa",
        "rảnh" to "rảnh không"
    )

    private val offensiveWords = setOf(
        "đm", "dm", "đmm", "dmm", "đcm", "dcm", "vl", "vcl", "vkl", "cc", "cl", "clm",
        "đéo", "deo", "lồn", "lon", "cặc", "cac", "đụ", "du", "đĩ", "fuck", "shit", "bitch", "asshole"
    )

    // High-frequency Vietnamese & English words for offline suggestions, spellcheck & Glide Typing
    val coreDictionary: List<String> = listOf(
        "không", "được", "người", "trong", "những", "nhiều", "chúng", "nhưng", "phải", "ngày",
        "thời", "gian", "việt", "nam", "thành", "công", "cuộc", "sống", "bạn", "mình",
        "anh", "em", "chị", "tôi", "này", "kia", "đó", "đây", "vậy", "thế",
        "làm", "đi", "chơi", "học", "ăn", "ngủ", "uống", "xem", "nghe", "nói",
        "viết", "đọc", "gửi", "nhận", "mua", "bán", "tìm", "biết", "hiểu", "nghĩ",
        "thích", "yêu", "nhớ", "thương", "buồn", "vui", "khỏe", "mệt", "đói", "no",
        "đẹp", "xấu", "nhanh", "chậm", "lớn", "nhỏ", "cao", "thấp", "mới", "cũ",
        "tốt", "hay", "đúng", "sai", "dễ", "khó", "gần", "xa", "sớm", "muộn",
        "hôm", "nay", "qua", "mai", "sáng", "trưa", "chiều", "tối", "đêm", "tuần",
        "tháng", "năm", "giờ", "phút", "giây", "bây", "lúc", "khi", "sau", "trước",
        "cảm", "ơn", "xin", "lỗi", "chào", "tạm", "biệt", "chúc", "mừng", "sinh",
        "nhật", "ngon", "giấc", "nha", "nhé", "nhỉ", "chứ", "đâu", "sao", "nào",
        "đang", "sẽ", "đã", "vẫn", "còn", "cũng", "rất", "quá", "lắm", "hơi",
        "luôn", "ngay", "thôi", "rồi", "chưa", "xong", "tiếp", "tục", "lại", "nữa",
        "cùng", "với", "cho", "của", "về", "từ", "đến", "tại", "bằng", "như",
        "vì", "nên", "nếu", "thì", "mà", "hoặc", "hay", "và", "nhà", "trường",
        "lớp", "bàn", "phím", "máy", "tính", "điện", "thoại", "ảnh", "hình", "video",
        "nhạc", "phim", "game", "tiền", "xe", "đường", "phố", "quán", "cơm", "phở",
        "trà", "sữa", "cà", "phê", "nước", "trời", "mưa", "nắng", "gió", "mây",
        "mọi", "thứ", "chuyện", "việc", "câu", "chữ", "tên", "tuổi", "số", "mã",
        "the", "and", "you", "that", "have", "for", "not", "with", "this", "but",
        "from", "they", "say", "she", "will", "one", "all", "would", "there", "their",
        "what", "out", "about", "who", "get", "which", "when", "make", "can", "like",
        "time", "just", "know", "take", "people", "into", "year", "your", "good", "some",
        "could", "them", "see", "other", "than", "then", "now", "look", "only", "come",
        "hello", "thanks", "thank", "please", "sorry", "morning", "night", "love", "happy", "okay",
        "android", "keyboard", "google", "github", "python", "kotlin", "minecraft", "liquid", "glass"
    )

    // Common typo auto-correct map (offline)
    private val typoFixes: Map<String, String> = mapOf(
        "khong" to "không",
        "duoc" to "được",
        "nguoi" to "người",
        "ngay" to "ngày",
        "chao" to "chào",
        "camon" to "cảm ơn",
        "xinloi" to "xin lỗi",
        "homnay" to "hôm nay",
        "homqua" to "hôm qua",
        "ngaymai" to "ngày mai",
        "teh" to "the",
        "recieve" to "receive",
        "dont" to "don't",
        "cant" to "can't",
        "wont" to "won't",
        "im" to "I'm",
        "ive" to "I've",
        "thx" to "thanks"
    )

    // Offline Next-Word Prediction (Bigram map)
    private val nextWordMap: Map<String, List<String>> = mapOf(
        "xin" to listOf("chào", "lỗi", "phép", "cảm ơn"),
        "cảm" to listOf("ơn", "giác", "thấy", "xúc"),
        "chào" to listOf("bạn", "anh", "chị", "em", "mọi người"),
        "hôm" to listOf("nay", "qua", "kia", "đó"),
        "ngày" to listOf("mai", "nay", "xưa", "hôm qua"),
        "đi" to listOf("chơi", "học", "làm", "ngủ", "ăn"),
        "ăn" to listOf("cơm", "gì", "chưa", "sáng", "tối"),
        "đang" to listOf("làm", "đi", "ăn", "học", "rảnh", "bận"),
        "không" to listOf("có", "biết", "sao", "phải", "được", "cần"),
        "mọi" to listOf("người", "thứ", "chuyện", "việc"),
        "chúc" to listOf("mừng", "ngủ ngon", "bạn", "anh"),
        "ngủ" to listOf("ngon", "chưa", "đi", "sớm"),
        "bạn" to listOf("ơi", "khỏe", "đang", "có", "nhé"),
        "anh" to listOf("ơi", "yêu", "đang", "có"),
        "em" to listOf("ơi", "yêu", "đang", "chào"),
        "làm" to listOf("gì", "việc", "sao", "được", "xong"),
        "ở" to listOf("đâu", "nhà", "đây", "trường"),
        "bao" to listOf("nhiêu", "giờ", "lâu"),
        "như" to listOf("thế nào", "vậy", "nhau"),
        "điện" to listOf("thoại", "nước", "tử"),
        "bàn" to listOf("phím", "học", "ghế"),
        "good" to listOf("morning", "night", "job", "luck"),
        "thank" to listOf("you", "god"),
        "how" to listOf("are", "do", "about", "much"),
        "see" to listOf("you", "ya")
    )

    val smartReplies: List<String> = listOf(
        "Ok nha 👍",
        "Đang bận xíu",
        "Chờ tí nhé",
        "Cảm ơn nhiều ❤️",
        "Được luôn!",
        "Tối nay nhé"
    )

    fun isOffensive(word: String): Boolean = offensiveWords.contains(word.trim().lowercase())

    fun autoCorrectWord(
        word: String,
        shortcuts: Map<String, String>,
        shorthandAuto: Boolean,
        autoCorrect: Boolean,
        grammarCheck: Boolean,
        blockOffensive: Boolean
    ): String {
        if (word.isEmpty()) return word
        val lower = word.lowercase()
        if (blockOffensive && isOffensive(lower)) return word

        if (shorthandAuto) {
            val sc = shortcuts[lower]
            if (!sc.isNullOrEmpty() && (!blockOffensive || !isOffensive(sc))) {
                return matchLeadingCase(word, sc)
            }
        }

        if (autoCorrect) {
            val fix = typoFixes[lower]
            if (!fix.isNullOrEmpty()) {
                return matchLeadingCase(word, fix)
            }
        }

        // Basic grammar fix: accidental double uppercase like "THế" -> "Thế"
        if (grammarCheck && word.length >= 3 && word[0].isUpperCase() && word[1].isUpperCase() && word[2].isLowerCase()) {
            return word[0] + word.substring(1).lowercase()
        }

        return word
    }

    private fun matchLeadingCase(source: String, target: String): String {
        return if (source.isNotEmpty() && source[0].isUpperCase()) {
            target.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        } else target
    }

    fun getWordSuggestions(
        currentWord: String,
        rawWord: String,
        shortcuts: Map<String, String>,
        learnedWords: List<String>,
        contactNames: List<String>,
        blockOffensive: Boolean
    ): List<String> {
        val out = LinkedHashSet<String>()
        val lcCur = currentWord.lowercase()
        val lcRaw = rawWord.lowercase()

        // 1. Exact shortcut match first
        val sc = shortcuts[lcCur] ?: shortcuts[lcRaw]
        if (!sc.isNullOrEmpty() && (!blockOffensive || !isOffensive(sc))) {
            out.add(sc)
        }

        // 2. Current composing word & raw word
        if (currentWord.isNotEmpty()) out.add(currentWord)
        if (rawWord.isNotEmpty() && rawWord != currentWord) out.add(rawWord)

        // 3. Typo fix suggestion
        val typo = typoFixes[lcCur] ?: typoFixes[lcRaw]
        if (!typo.isNullOrEmpty()) out.add(typo)

        // 4. Prefix matches from learned words, contacts, core dictionary
        if (lcCur.length >= 2) {
            for (w in learnedWords) {
                if (w.lowercase().startsWith(lcCur) && w.lowercase() != lcCur) {
                    if (!blockOffensive || !isOffensive(w)) out.add(w)
                    if (out.size >= 7) break
                }
            }
            for (c in contactNames) {
                if (c.lowercase().startsWith(lcCur)) {
                    out.add(c)
                    if (out.size >= 8) break
                }
            }
            for (w in coreDictionary) {
                if (w.startsWith(lcCur) && w != lcCur) {
                    if (!blockOffensive || !isOffensive(w)) out.add(w)
                    if (out.size >= 9) break
                }
            }
        }

        return out.take(8)
    }

    fun getNextWordSuggestions(previousWord: String, blockOffensive: Boolean): List<String> {
        val prev = previousWord.trim().lowercase()
        val list = nextWordMap[prev] ?: return emptyList()
        return if (blockOffensive) list.filter { !isOffensive(it) } else list
    }

    // ---- Offline Glide Typing Path Matcher ----
    fun matchGlidePath(
        touchedKeys: List<Char>,
        learnedWords: List<String>,
        shortcuts: Map<String, String>,
        blockOffensive: Boolean
    ): String? {
        if (touchedKeys.size < 2) return null
        // Collapse consecutive duplicates
        val seq = StringBuilder()
        for (c in touchedKeys) {
            val lc = c.lowercaseChar()
            if (seq.isEmpty() || seq.last() != lc) seq.append(lc)
        }
        val path = seq.toString()
        if (path.length < 2) return null

        val first = path.first()
        val last = path.last()

        val candidates = LinkedHashSet<String>()
        learnedWords.forEach { candidates.add(it) }
        shortcuts.values.forEach { if (!it.contains(' ')) candidates.add(it) }
        coreDictionary.forEach { candidates.add(it) }

        var bestWord: String? = null
        var bestScore = -1.0

        for (word in candidates) {
            if (blockOffensive && isOffensive(word)) continue
            val plain = stripVietnameseDiacritics(word).lowercase()
            if (plain.length < 2) continue
            if (plain.first() != first) continue
            if (plain.last() != last) continue

            // Check ordered subsequence match of plain inside path
            var pi = 0
            var matched = 0
            for (ch in plain) {
                var found = false
                while (pi < path.length) {
                    if (path[pi] == ch) {
                        matched++
                        pi++
                        found = true
                        break
                    }
                    pi++
                }
                if (!found) break
            }
            if (matched == plain.length) {
                val lenPenalty = kotlin.math.abs(path.length - plain.length) * 0.35
                val score = plain.length * 2.0 - lenPenalty
                if (score > bestScore) {
                    bestScore = score
                    bestWord = word
                }
            }
        }
        return bestWord
    }

    private fun stripVietnameseDiacritics(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            sb.append(
                when (c.lowercaseChar()) {
                    'á','à','ả','ã','ạ','ă','ắ','ằ','ẳ','ẵ','ặ','â','ấ','ầ','ẩ','ẫ','ậ' -> 'a'
                    'é','è','ẻ','ẽ','ẹ','ê','ế','ề','ể','ễ','ệ' -> 'e'
                    'í','ì','ỉ','ĩ','ị' -> 'i'
                    'ó','ò','ỏ','õ','ọ','ô','ố','ồ','ổ','ỗ','ộ','ơ','ớ','ờ','ở','ỡ','ợ' -> 'o'
                    'ú','ù','ủ','ũ','ụ','ư','ứ','ừ','ử','ữ','ự' -> 'u'
                    'ý','ỳ','ỷ','ỹ','ỵ' -> 'y'
                    'đ' -> 'd'
                    else -> c.lowercaseChar()
                }
            )
        }
        return sb.toString()
    }

    // ---- Clipboard Entity Extractor (Phone, Email, URL, OTP, Address) ----
    fun extractEntities(text: String): List<ExtractedEntity> {
        val out = mutableListOf<ExtractedEntity>()
        val seen = HashSet<String>()

        fun addUnique(type: String, value: String) {
            val v = value.trim()
            if (v.isNotEmpty() && seen.add(v)) out.add(ExtractedEntity(type, v))
        }

        // URLs
        Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE).findAll(text).forEach {
            addUnique("Link", it.value.trimEnd('.', ',', ')', ']'))
        }
        // Emails
        Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").findAll(text).forEach {
            addUnique("Email", it.value)
        }
        // Vietnamese & international phone numbers
        Regex("(?:\\+84|0)(?:\\s?[0-9]){8,10}\\b").findAll(text).forEach {
            addUnique("SĐT", it.value.replace(" ", ""))
        }
        // 4-8 digit OTP / Verification codes
        Regex("\\b[0-9]{4,8}\\b").findAll(text).forEach { m ->
            val v = m.value
            if (!seen.any { it.contains(v) }) addUnique("Mã số", v)
        }
        // Vietnamese address lines
        for (line in text.split("\n")) {
            val lower = line.lowercase()
            if (line.length in 10..120 && (
                    lower.contains("đường ") || lower.contains("phường ") ||
                        lower.contains("quận ") || lower.contains("huyện ") ||
                        lower.contains("xã ") || lower.contains("tỉnh ") ||
                        lower.contains("tp.") || lower.contains("số nhà")
                )
            ) {
                addUnique("Địa chỉ", line.trim())
            }
        }
        return out.take(10)
    }
}
