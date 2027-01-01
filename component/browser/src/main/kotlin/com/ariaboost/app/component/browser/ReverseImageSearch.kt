package com.ariaboost.app.component.browser

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Reverse image search engines & upload endpoints reused from
 * dmsource/smali/acr/browser/lightning/constant/StartPageHelper.smali
 */
enum class ReverseImageEngine(
    val id: String,
    val displayName: String,
    val uploadPageUrl: String,
    private val imageUrlTemplate: String,
) {
    GOOGLE_LENS(
        id = "google_lens",
        displayName = "Google Lens",
        uploadPageUrl = "https://lens.google.com/upload",
        imageUrlTemplate = "https://lens.google.com/uploadbyurl?url=%s",
    ),
    BING_VISUAL(
        id = "bing_visual",
        displayName = "Bing Visual Search",
        uploadPageUrl = "https://www.bing.com/images/search?view=detailv2&iss=sbiupload&FORM=SBICAM&sbisrc=ImgPicker&idpbck=1",
        imageUrlTemplate = "https://www.bing.com/images/search?view=detailv2&iss=sbi&form=SBIVSP&sbisrc=UrlPaste&q=imgurl:%s",
    ),
    YANDEX_IMAGES(
        id = "yandex_images",
        displayName = "Yandex Images",
        uploadPageUrl = "https://yandex.com/images/search?rpt=imageview",
        imageUrlTemplate = "https://yandex.com/images/search?rpt=imageview&url=%s",
    ),
    TINEYE(
        id = "tineye",
        displayName = "TinEye",
        uploadPageUrl = "https://tineye.com/",
        imageUrlTemplate = "https://tineye.com/search?url=%s",
    ),
    SAUCENAO(
        id = "saucenao",
        displayName = "SauceNAO",
        uploadPageUrl = "https://saucenao.com/search.php",
        imageUrlTemplate = "https://saucenao.com/search.php?url=%s",
    ),
    SOGOU(
        id = "sogou",
        displayName = "Sogou",
        uploadPageUrl = "https://pic.sogou.com/",
        imageUrlTemplate = "https://pic.sogou.com/ris?query=%s",
    ),
    ;

    fun buildSearchByImageUrl(imageUrl: String): String {
        val trimmed = imageUrl.trim()
        if (trimmed.isEmpty()) return uploadPageUrl
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return imageUrlTemplate.replace("%s", encoded)
    }

    companion object {
        fun fromId(id: String?): ReverseImageEngine {
            if (id.isNullOrBlank()) return GOOGLE_LENS
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GOOGLE_LENS
        }
    }
}
