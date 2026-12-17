package com.rajiya.ai.data

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.net.Uri
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.VideoView
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.rajiya.ai.R

object AdManager {
    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (!initialized) {
            initialized = true
            try {
                MobileAds.initialize(context.applicationContext) {}
            } catch (_: Exception) {
            }
        }
    }

    fun showRewardedAdIfRequired(
        activity: Activity?,
        isVipOrOwner: Boolean,
        adsEnabled: Boolean,
        unitId: String,
        onProceed: () -> Unit
    ) {
        if (activity == null || isVipOrOwner || !adsEnabled) {
            onProceed()
            return
        }
        val cleanUnit = unitId.trim()
        if (cleanUnit.isBlank()) {
            showBuiltInPromoVideo(activity, onProceed)
            return
        }
        ensureInitialized(activity)
        try {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                activity,
                cleanUnit,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        showBuiltInPromoVideo(activity, onProceed)
                    }

                    override fun onAdLoaded(ad: RewardedAd) {
                        var proceeded = false
                        fun safeProceed() {
                            if (!proceeded) {
                                proceeded = true
                                onProceed()
                            }
                        }
                        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                            override fun onAdDismissedFullScreenContent() {
                                safeProceed()
                            }

                            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                                safeProceed()
                            }
                        }
                        ad.show(activity) {}
                    }
                }
            )
        } catch (_: Exception) {
            showBuiltInPromoVideo(activity, onProceed)
        }
    }

    private fun showBuiltInPromoVideo(activity: Activity, onProceed: () -> Unit) {
        activity.runOnUiThread {
            try {
                var proceeded = false
                fun safeProceed() {
                    if (!proceeded) {
                        proceeded = true
                        onProceed()
                    }
                }
                val container = FrameLayout(activity).apply {
                    setPadding(24, 24, 24, 12)
                }
                val videoView = VideoView(activity).apply {
                    val uri = Uri.parse("android.resource://${activity.packageName}/${R.raw.sagor_promo}")
                    setVideoURI(uri)
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        720,
                        Gravity.CENTER
                    )
                }
                container.addView(videoView)

                val dialog = AlertDialog.Builder(activity)
                    .setTitle("SAGOR AI — Featured Showcase")
                    .setView(container)
                    .setCancelable(false)
                    .setPositiveButton("Continue") { d, _ ->
                        try { videoView.stopPlayback() } catch (_: Exception) {}
                        d.dismiss()
                        safeProceed()
                    }
                    .create()

                videoView.setOnCompletionListener {
                    if (dialog.isShowing) dialog.dismiss()
                    safeProceed()
                }
                videoView.setOnErrorListener { _, _, _ ->
                    if (dialog.isShowing) dialog.dismiss()
                    safeProceed()
                    true
                }
                dialog.setOnShowListener { videoView.start() }
                dialog.show()
            } catch (_: Exception) {
                onProceed()
            }
        }
    }
}
