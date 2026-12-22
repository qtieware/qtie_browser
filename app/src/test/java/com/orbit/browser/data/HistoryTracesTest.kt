package com.orbit.browser.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryTracesTest {
    private val files = listOf("news.example.com.png" to 1_000L, "shop.example.com.png" to 5_000L, "bank.example.com.png" to 9_000L, "notes.txt" to 9_000L)

    @Test fun allVisitedIconsGoExceptBookmarkedHosts() {
        assertEquals(
            listOf("news.example.com.png", "bank.example.com.png"),
            HistoryTraces.staleIcons(files, setOf("shop.example.com"), 0L),
        )
        assertEquals(emptyList<String>(), HistoryTraces.staleIcons(files, setOf("news.example.com", "shop.example.com", "bank.example.com"), 0L))
    }

    @Test fun rangeOnlyTakesIconsWrittenSince() {
        assertEquals(listOf("shop.example.com.png", "bank.example.com.png"), HistoryTraces.staleIcons(files, emptySet(), 5_000L))
        assertEquals(listOf("bank.example.com.png"), HistoryTraces.staleIcons(files, setOf("shop.example.com"), 5_000L))
        assertEquals(emptyList<String>(), HistoryTraces.staleIcons(files, emptySet(), 10_000L))
    }

    @Test fun extLinkLogFollowsTheSameRange() {
        val log = listOf(
            ExtLinkLog.Entry("kakaotalk", 9_000L, listOf("shop.example.com")),
            ExtLinkLog.Entry("tel", 1_000L, listOf("old.example.com")),
        )
        assertEquals(emptyList<ExtLinkLog.Entry>(), ExtLinkLog.clearSince(log, 0L))
        assertEquals(listOf("tel"), ExtLinkLog.clearSince(log, 5_000L).map { it.key })
        assertEquals(listOf("kakaotalk", "tel"), ExtLinkLog.clearSince(log, 10_000L).map { it.key })
    }
}
