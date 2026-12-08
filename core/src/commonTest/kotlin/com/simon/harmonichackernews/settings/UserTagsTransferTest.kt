package com.simon.harmonichackernews.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UserTagsTransferTest {
    @Test
    fun exportWritesHeaderSortedByUsernameAndRoundTrips() {
        val tags = mapOf("zed" to "Friend", "Alice" to "Maintainer", "bob" to "reader")
        val colors = mapOf("Alice" to UserTagColor.Purple, "bob" to UserTagColor.Theme)
        val csv = UserTagsTransfer.csv(tags, colors)
        assertEquals(
            "username,category,color\r\nAlice,Maintainer,Purple\r\nbob,reader,Theme\r\nzed,Friend,Theme\r\n",
            csv,
        )
        assertEquals(
            listOf(
                ImportedUserTag("Alice", "Maintainer", UserTagColor.Purple),
                ImportedUserTag("bob", "reader", UserTagColor.Theme),
                ImportedUserTag("zed", "Friend", UserTagColor.Theme),
            ),
            UserTagsTransfer.parse(csv),
        )
    }

    @Test
    fun plainUsernameTagFileUsesDefaultCategory() {
        assertEquals(
            listOf(ImportedUserTag("pg", "creator", UserTagColor.Theme)),
            UserTagsTransfer.parse("pg,creator\n"),
        )
    }

    @Test
    fun parsesHeaderBomCrlfQuotesAndUnknownColor() {
        val content = "\uFEFFusername,category,color\r\n" +
            "\"some one\",\"tag, with comma\",purple\r\n" +
            "\"say \"\"hi\"\"\",quoted,chartreuse\r\n" +
            "\r\n" +
            ",missing user,Red\r\n" +
            "noCategory,,\r\n"
        assertEquals(
            listOf(
                ImportedUserTag("some one", "tag, with comma", UserTagColor.Purple),
                ImportedUserTag("say \"hi\"", "quoted", UserTagColor.Theme),
                ImportedUserTag("noCategory", UserTagsTransfer.DEFAULT_CATEGORY, UserTagColor.Theme),
            ),
            UserTagsTransfer.parse(content),
        )
    }

    @Test
    fun oversizedInputIsRejected() {
        val content = "username,category\r\n" + buildString {
            while (length <= UserTagsTransfer.MAX_CHARS) append("x,Imported\r\n")
        }
        assertTrue(UserTagsTransfer.parse(content).isEmpty())
    }

    @Test
    fun importMergesAndImportedEntriesWin() {
        val tags = UserTagsRepository(TestKeyValueStore())
        tags.setTag("existing", "Kept", UserTagColor.Green)
        tags.setTag("conflict", "Old", UserTagColor.Red)
        val applied = UserTagsTransfer.applyTo(
            tags,
            listOf(
                ImportedUserTag("Conflict", "New", UserTagColor.Blue),
                ImportedUserTag("added", "Imported"),
            ),
        )
        assertEquals(2, applied)
        assertEquals("Kept", tags.tagFor("existing"))
        assertEquals(UserTagColor.Green, tags.colorFor("existing"))
        assertEquals("New", tags.tagFor("Conflict"))
        assertEquals(UserTagColor.Blue, tags.colorFor("Conflict"))
        assertEquals("Imported", tags.tagFor("added"))
    }

    @Test
    fun exportFilenameIsDated() {
        assertEquals("HarmonicUserTags2026-8-12.csv", UserTagsTransfer.filename(2026, 8, 12))
    }
}
