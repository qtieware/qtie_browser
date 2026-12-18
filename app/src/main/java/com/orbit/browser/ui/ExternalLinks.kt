package com.orbit.browser.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import com.orbit.browser.R
import com.orbit.browser.data.ExtLinkLog
import com.orbit.browser.data.Prefs
import com.orbit.browser.util.UrlUtils

/**
 * 외부 앱으로 가는 링크(tel:, mailto:, kakaotalk:, intent: …) 열기 (명세 5.2, T18).
 * 탭 화면과 웹앱 창이 같이 쓴다 (W20-8: 웹앱 창에서는 열리지 않고 오류 페이지가 떴다).
 * [loadFallback]: intent: 링크를 받을 앱이 없을 때 browser_fallback_url을 이 화면에서 연다.
 *
 * - scheme 목록 제한은 없다(T18). 위험한 scheme(javascript:, file:, content: …)은 [ExtLinkLog.keysOf]가 거른다.
 * - 사용자가 누른 링크는 설정(항상 묻기·바로 열기·열지 않기)을 따른다. 조작 없는 이동은 묻는다("열지 않기"면 열지도 묻지도 않는다).
 * - 종류는 실제로 열 Intent(parseUri 결과)의 data scheme·package로 정한다. 하나라도 차단이면 열지 않고 알린다. 연 종류는 기록한다(시크릿 탭 제외).
 * - 앱 목록을 조회하지 않는다(매니페스트 queries 없음, W27): 앱 이름 대신 링크 종류를 보인다.
 */
class ExternalLinks(private val activity: ComponentActivity, private val loadFallback: (String) -> Unit) {

    /** 확인 창이 떠 있으면 같은 페이지의 연속 시도를 또 묻지 않는다. */
    private var prompt: AlertDialog? = null
    val prompting: Boolean get() = prompt?.isShowing == true

    private val prefs by lazy { Prefs(activity) }

    private fun toast(res: Int, vararg args: Any) =
        Toast.makeText(activity, activity.getString(res, *args), Toast.LENGTH_SHORT).show()

    private fun noApp() = toast(R.string.no_app_for_link)

    /**
     * 열 Intent를 먼저 만들고(intent:·android-app:은 Intent.parseUri) 그 Intent의 data scheme·package로 링크 종류를 정한다.
     * T29-1: 전에는 주소 글자로 종류를 정해 `scheme=kakao%74alk`나 `package=`만 쓴 intent:로 차단·항상 열기를 피할 수 있었다.
     */
    private fun resolve(uri: Uri): Pair<Intent, ExtLinkLog.Keys>? {
        val scheme = uri.scheme?.lowercase()
        val intent = if (scheme == "intent" || scheme == "android-app") {
            try {
                Intent.parseUri(uri.toString(), if (scheme == "intent") Intent.URI_INTENT_SCHEME else Intent.URI_ANDROID_APP_SCHEME)
            } catch (_: Throwable) { return null }
        } else Intent(Intent.ACTION_VIEW, uri)
        val keys = ExtLinkLog.keysOf(scheme, intent.data?.scheme, intent.`package`) ?: return null
        return intent to keys
    }

    /** 차단한 종류면 알리고 true. */
    private fun blocked(keys: ExtLinkLog.Keys): Boolean {
        val k = ExtLinkLog.blockedBy(keys, prefs.extLinkBlocked) ?: return false
        toast(R.string.ext_link_blocked, k)
        return true
    }

    /** 사용자가 누른 링크. 항상 true(이 이동은 여기서 끝난다). */
    fun open(uri: Uri, pageUrl: String, incognito: Boolean): Boolean {
        val (intent, keys) = resolve(uri) ?: run { noApp(); return true }
        if (blocked(keys)) return true
        when {
            prefs.extLinkMode == MODE_NEVER -> toast(R.string.ext_link_off)
            prefs.extLinkMode == MODE_OPEN || ExtLinkLog.alwaysOpen(keys, prefs.extLinkAlways) -> launch(intent, keys.primary, pageUrl, incognito)
            else -> confirm(intent, keys, pageUrl, incognito)
        }
        return true
    }

    /** 사용자 조작 없이(스크립트·자동 이동) 외부 앱으로 가려 한다: 묻는다. "열지 않기"면 묻지 않고 그냥 둔다(T29-2). */
    fun ask(pageUrl: String, uri: Uri, incognito: Boolean) {
        if (prompting || prefs.extLinkMode == MODE_NEVER) return
        val (intent, keys) = resolve(uri) ?: return
        if (blocked(keys)) return
        confirm(intent, keys, pageUrl, incognito, allowAlways = false)
    }

    private fun confirm(intent: Intent, keys: ExtLinkLog.Keys, pageUrl: String, incognito: Boolean, allowAlways: Boolean = true) {
        if (prompting) return
        val key = keys.primary
        val b = AlertDialog.Builder(activity)
            .setMessage(activity.getString(R.string.external_open_prompt, UrlUtils.host(pageUrl).ifEmpty { "?" }, key))
            .setPositiveButton(R.string.external_open) { _, _ -> launch(intent, key, pageUrl, incognito) }
            .setNegativeButton(android.R.string.cancel, null)
        // 다음부터 이 종류는 묻지 않고 연다 (누른 링크에만, 시크릿 탭에서는 남기지 않는다). scheme·package 모두를 허용한다
        if (allowAlways && !incognito) b.setNeutralButton(R.string.ext_link_always) { _, _ ->
            prefs.extLinkAlways = (prefs.extLinkAlways + keys.all).distinct()
            launch(intent, key, pageUrl, incognito)
        }
        prompt = b.show()
    }

    private fun launch(intent: Intent, key: String, pageUrl: String, incognito: Boolean) {
        // W7 리뷰 4: 다른 앱 내부 화면을 직접 겨냥하지 못하게 component·selector를 지우고 BROWSABLE만
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        intent.component = null
        intent.selector = null
        // 받은 앱이 이 앱의 파일·권한을 넘겨받지 못하게
        intent.flags = (intent.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION).inv()) or Intent.FLAG_ACTIVITY_NEW_TASK
        // 안의 data가 위험한 scheme이면 열지 않는다 (intent://…#Intent;scheme=file 등)
        intent.data?.scheme?.lowercase()?.let { if (it in ExtLinkLog.DANGEROUS && it != "http" && it != "https") { noApp(); return } }
        try {
            activity.startActivity(intent)
            if (!incognito) prefs.extLinkLog = ExtLinkLog.record(prefs.extLinkLog, key, UrlUtils.host(pageUrl), System.currentTimeMillis())
        } catch (_: ActivityNotFoundException) {
            notInstalled(intent)
        } catch (_: SecurityException) {
            noApp()
        }
    }

    /** 받을 앱이 없다: browser_fallback_url(http(s)만) → 패키지가 있으면 Play 스토어 → 안내. */
    private fun notInstalled(intent: Intent) {
        val fallback = intent.getStringExtra("browser_fallback_url")
        if (fallback != null && UrlUtils.isHttp(fallback)) { loadFallback(fallback); return }
        val pkg = intent.`package`?.takeIf { ExtLinkLog.validKey(it) && it.contains('.') }
        if (pkg == null) { noApp(); return }
        prompt = AlertDialog.Builder(activity)
            .setMessage(R.string.ext_link_no_app)
            .setPositiveButton(R.string.ext_link_store) { _, _ ->
                val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try { activity.startActivity(market) } catch (_: ActivityNotFoundException) {
                    loadFallback("https://play.google.com/store/apps/details?id=$pkg")
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        const val MODE_ASK = 0
        const val MODE_OPEN = 1
        const val MODE_NEVER = 2
    }
}
