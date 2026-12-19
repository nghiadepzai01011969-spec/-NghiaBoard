package com.nghiaboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V7UpgradeUnitTest {

    private data class StubMedia(
        val id: Long,
        val displayName: String,
        val isScreenshot: Boolean,
        val dateAddedSec: Long
    )

    @Test
    fun vietnameseTelexAndVniCoreIntact() {
        var telex = ""
        for (ch in "vieejt") {
            telex = VietnameseInput.processTelex(telex, ch)
        }
        assertEquals("việt", telex)

        var telexD = ""
        for (ch in "ddi") {
            telexD = VietnameseInput.processTelex(telexD, ch)
        }
        assertEquals("đi", telexD)

        var vni = ""
        for (ch in "viet65") {
            vni = if (VietnameseInput.isVniModifier(ch)) {
                VietnameseInput.processVni(vni, ch)
            } else {
                vni + ch
            }
        }
        assertEquals("việt", vni)
    }

    @Test
    fun languageCatalogIntegrityIncludingAbcd() {
        val all = LanguageCatalog.allLanguages
        assertEquals(165, all.size)
        assertEquals(all.size, all.map { it.id }.toSet().size)

        val viTelex = LanguageCatalog.findById("vi_telex")
        val viVni = LanguageCatalog.findById("vi_vni_pc")
        val viAbcd = LanguageCatalog.findById("abcd_vn")
        val enAbcd = LanguageCatalog.findById("en_abcd")

        assertEquals(KeyboardLayoutType.VI_TELEX, viTelex.layout)
        assertEquals(KeyboardLayoutType.VI_VNI_PC, viVni.layout)
        assertEquals(KeyboardLayoutType.ABCD, viAbcd.layout)
        assertEquals(KeyboardLayoutType.ABCD, enAbcd.layout)

        val (r1, r2, r3) = LanguageCatalog.getRowsForLayout(KeyboardLayoutType.ABCD)
        assertEquals(listOf("a", "b", "c", "d", "e", "f", "g", "h", "i", "j"), r1)
        assertEquals(9, r2.size)
        assertEquals(7, r3.size)
    }

    @Test
    fun commitContentCompatInspectionHandlesChatAppsAndFormats() {
        val zaloWildcard = V7MediaCompat.evaluateMimeTypes("com.zing.zalo", listOf("image/*"))
        assertTrue(zaloWildcard.isSupported)
        assertEquals("Zalo", zaloWildcard.appDisplayName)
        assertTrue(zaloWildcard.supportsPng && zaloWildcard.supportsJpeg && zaloWildcard.supportsGif)
        assertTrue(zaloWildcard.badgeText.contains("Zalo"))
        assertTrue(zaloWildcard.badgeText.contains("image/*"))

        val messengerPngJpg = V7MediaCompat.evaluateMimeTypes(
            "com.facebook.orca",
            listOf("image/png", "IMAGE/JPEG")
        )
        assertTrue(messengerPngJpg.isSupported)
        assertEquals("Messenger", messengerPngJpg.appDisplayName)
        assertTrue(messengerPngJpg.supportsPng && messengerPngJpg.supportsJpeg)
        assertFalse(messengerPngJpg.supportsGif)
        assertTrue(messengerPngJpg.badgeText.contains("PNG/JPG"))

        val plainNote = V7MediaCompat.evaluateMimeTypes("com.example.notes", emptyList())
        assertFalse(plainNote.isSupported)
        assertTrue(plainNote.badgeText.contains("không nhận commitContent"))
    }

    @Test
    fun mediaFilterAndPinningSortsCorrectly() {
        val items = listOf(
            StubMedia(id = 1L, displayName = "IMG_001.jpg", isScreenshot = false, dateAddedSec = 100L),
            StubMedia(id = 2L, displayName = "Screenshot_2026.png", isScreenshot = true, dateAddedSec = 200L),
            StubMedia(id = 3L, displayName = "IMG_002.jpg", isScreenshot = false, dateAddedSec = 300L),
            StubMedia(id = 4L, displayName = "Screenshot_old.png", isScreenshot = true, dateAddedSec = 150L)
        )
        val pinned = setOf(4L)

        // Filter 0: All -> pinned item 4 first, then newest 3, 2, 1
        val allSorted = V7MediaCompat.filterAndSortByMeta(
            items, pinned, filterMode = 0,
            idOf = { it.id }, isScreenshotOf = { it.isScreenshot }, dateOf = { it.dateAddedSec }
        )
        assertEquals(listOf(4L, 3L, 2L, 1L), allSorted.map { it.id })

        // Filter 1: Screenshots only -> pinned screenshot 4 first, then screenshot 2
        val screenshotsOnly = V7MediaCompat.filterAndSortByMeta(
            items, pinned, filterMode = 1,
            idOf = { it.id }, isScreenshotOf = { it.isScreenshot }, dateOf = { it.dateAddedSec }
        )
        assertEquals(listOf(4L, 2L), screenshotsOnly.map { it.id })

        // Filter 2: Pinned only -> item 4
        val pinnedOnly = V7MediaCompat.filterAndSortByMeta(
            items, pinned, filterMode = 2,
            idOf = { it.id }, isScreenshotOf = { it.isScreenshot }, dateOf = { it.dateAddedSec }
        )
        assertEquals(listOf(4L), pinnedOnly.map { it.id })
    }

    @Test
    fun languageSearchSupportsVietnameseAccentFreeQueries() {
        val viTelex = LanguageCatalog.findById("vi_telex")
        val viAbcd = LanguageCatalog.findById("abcd_vn")
        val japanese = LanguageCatalog.allLanguages.firstOrNull { it.code == "ja" }

        assertTrue(V7MediaCompat.matchesLanguageQuery(viTelex, "tieng viet"))
        assertTrue(V7MediaCompat.matchesLanguageQuery(viTelex, "telex"))
        assertTrue(V7MediaCompat.matchesLanguageQuery(viAbcd, "abcd"))
        assertNotNull(japanese)
        assertTrue(V7MediaCompat.matchesLanguageQuery(japanese!!, "nhat"))
    }

    @Test
    fun textIntelligenceEntitiesAndShorthandWork() {
        val entities = TextIntelligence.extractEntities("Gọi 0987654321 hoặc mail test@nghiaboard.vn https://example.com")
        assertTrue(entities.any { it.type == "SĐT" && it.value == "0987654321" })
        assertTrue(entities.any { it.type == "Email" && it.value == "test@nghiaboard.vn" })
        assertTrue(entities.any { it.type == "Link" && it.value == "https://example.com" })

        val autoShorthand = TextIntelligence.autoCorrectWord(
            word = "ko",
            shortcuts = TextIntelligence.defaultVietnameseShortcuts,
            shorthandAuto = true,
            autoCorrect = true,
            grammarCheck = true,
            blockOffensive = true
        )
        assertEquals("không", autoShorthand)

        val autoTypo = TextIntelligence.autoCorrectWord(
            word = "duoc",
            shortcuts = emptyMap(),
            shorthandAuto = false,
            autoCorrect = true,
            grammarCheck = true,
            blockOffensive = true
        )
        assertEquals("được", autoTypo)
    }

    @Test
    fun backspaceComposingSyncAndUnicodeDeletionHelpersWork() {
        // Emoji surrogate pair dropped cleanly as 1 code point (never leaves broken half-surrogate)
        assertEquals("Ok ", V7InputHelper.dropLastCodePoint("Ok 👍"))
        assertEquals("việ", V7InputHelper.dropLastCodePoint("việt"))
        assertEquals("", V7InputHelper.dropLastCodePoint("a"))

        // Composing sync verification catches stale buffers
        assertTrue(V7InputHelper.isComposingInSync("việt", "xin chào việt"))
        assertFalse(V7InputHelper.isComposingInSync("việt", "xin chào "))
        assertFalse(V7InputHelper.isComposingInSync("việt", null))

        // Raw & password input fields bypass composing
        assertTrue(V7InputHelper.shouldBypassComposing(android.text.InputType.TYPE_NULL))
        assertTrue(
            V7InputHelper.shouldBypassComposing(
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            )
        )
        assertFalse(V7InputHelper.shouldBypassComposing(android.text.InputType.TYPE_CLASS_TEXT))
    }
}
