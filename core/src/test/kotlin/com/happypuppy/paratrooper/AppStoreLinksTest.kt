package com.happypuppy.paratrooper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStoreLinksTest {

    @Test
    fun validNumericAppIdBuildsWriteReviewUrl() {
        assertTrue(AppStoreLinks.isValidAppId("6741234567"))
        assertEquals(
            "https://apps.apple.com/app/id6741234567?action=write-review",
            AppStoreLinks.writeReviewUrl("6741234567"),
        )
        assertEquals(
            "https://apps.apple.com/app/id6741234567?action=write-review",
            AppStoreLinks.writeReviewUrl("  6741234567  "),
        )
    }

    @Test
    fun blankOrNonNumericAppIdReturnsNull() {
        val invalidIds = listOf("", "   ", "abc123", "id6741234567", "\${app.appleAppId}")
        for (id in invalidIds) {
            assertFalse("Expected invalid appId for '$id'", AppStoreLinks.isValidAppId(id))
            assertNull("Expected null review URL for '$id'", AppStoreLinks.writeReviewUrl(id))
        }
    }
}
