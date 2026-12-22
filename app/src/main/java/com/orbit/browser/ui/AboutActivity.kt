package com.orbit.browser.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.orbit.browser.R
import com.orbit.browser.databinding.ActivityAboutBinding

/**
 * 앱 정보 화면.
 */
class AboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupSystemBars()

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.aboutContent.limitContentWidth()

        binding.versionPill.text = getString(R.string.version_label, com.orbit.browser.BuildConfig.VERSION_NAME)
        binding.aboutSourceValue.text = getString(R.string.about_source_url).removePrefix("https://")
        binding.aboutContactValue.text = getString(R.string.about_contact_url).removePrefix("https://")
        binding.aboutSource.setOnClickListener { open(getString(R.string.about_source_url)) }
        binding.aboutContactValue.setOnClickListener { open(getString(R.string.about_contact_url)) }
        binding.aboutEmailValue.setOnClickListener { sendMail(getString(R.string.about_contact_email)) }
        // 개인정보 처리방침 (T29-4, Play 요구): 한국어 /privacy/, 그 밖은 영어 /privacy/en/
        binding.aboutPrivacyValue.text = getString(R.string.about_privacy_url).removePrefix("https://")
        binding.aboutPrivacy.setOnClickListener { open(getString(R.string.about_privacy_url)) }
        // 라이선스 절이 보이게 내려서 연다 (W31). W34에 설정의 "오픈소스 라이선스" 줄은 없앴고, 이 화면 안의 라이선스 절이 고지 경로다.
        if (intent.getBooleanExtra(EXTRA_LICENSES, false)) {
            binding.aboutLicensesHeader.post {
                (binding.aboutContent.parent as? androidx.core.widget.NestedScrollView)?.scrollTo(0, binding.aboutLicensesHeader.top)
            }
        }
    }

    companion object {
        const val EXTRA_LICENSES = "licenses"
    }

    /** 주소를 이 앱의 새 탭으로 연다. */
    private fun open(url: String) {
        startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .setClass(this, MainActivity::class.java)
        )
        finish()
    }

    /** 메일 앱으로 문의 메일을 쓴다. 메일 앱이 없으면 주소만 알린다. */
    private fun sendMail(addr: String) {
        val i = android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:$addr"))
        try { startActivity(i) } catch (_: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(this, addr, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSystemBars() {
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isNight
        controller.isAppearanceLightNavigationBars = !isNight
    }
}
