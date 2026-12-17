package com.happypuppy.paratrooper

object AppStoreLinks {
    fun isValidAppId(appId: String): Boolean =
        appId.isNotEmpty() && appId.all { it in '0'..'9' }

    fun writeReviewUrl(appId: String): String? {
        val id = appId.trim()
        return if (isValidAppId(id)) "https://apps.apple.com/app/id$id?action=write-review" else null
    }
}
