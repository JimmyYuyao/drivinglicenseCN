package com.jimmyyuyao.drivinglicensecn

import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.tencent.kuikly.core.render.android.IKuiklyRenderExport
import com.tencent.kuikly.core.render.android.adapter.KuiklyRenderAdapterManager
import com.tencent.kuikly.core.render.android.expand.KuiklyRenderViewBaseDelegator
import com.tencent.kuikly.core.render.android.expand.KuiklyRenderViewBaseDelegatorDelegate

class MainActivity : AppCompatActivity(), KuiklyRenderViewBaseDelegatorDelegate {
    private val render = KuiklyRenderViewBaseDelegator(this)

    override fun registerExternalModule(kuiklyRenderExport: IKuiklyRenderExport) {
        super.registerExternalModule(kuiklyRenderExport)
        val app = applicationContext
        kuiklyRenderExport.moduleExport("KRPracticeModule") { KRPracticeModule(app) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = FrameLayout(this)
        setContentView(container)
        KuiklyRenderAdapterManager.krImageAdapter = StudyImages(applicationContext)
        val figures = runCatching { assets.list("bank").orEmpty().joinToString("|") }.getOrDefault("")
        val parameters = updateAppearance(resources.configuration) + ("bankFiles" to figures)
        render.onAttach(container, "", "StudyHome", parameters)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (render.onBackPressed()) return
                isEnabled = false
                try {
                    onBackPressedDispatcher.onBackPressed()
                } finally {
                    isEnabled = true
                }
            }
        })
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        render.sendEvent("themeDidChanged", updateAppearance(newConfig))
    }

    private fun updateAppearance(config: Configuration): Map<String, Boolean> {
        val night = config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        window.statusBarColor = getColor(R.color.sky)
        val controls = WindowCompat.getInsetsController(window, window.decorView)
        controls.isAppearanceLightStatusBars = !night
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.navigationBarColor = getColor(R.color.paper)
            controls.isAppearanceLightNavigationBars = !night
        }
        return mapOf("isNightMode" to night, "largeType" to (config.fontScale > 1.1f))
    }

    override fun onResume() {
        super.onResume()
        render.onResume()
    }

    override fun onPause() {
        render.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        render.onDetach()
        super.onDestroy()
    }
}
