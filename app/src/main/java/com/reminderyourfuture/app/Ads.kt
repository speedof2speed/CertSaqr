package com.reminderyourfuture.app

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlin.concurrent.thread

// TEST IDs: replace with your own before publishing (the App ID is also in AndroidManifest.xml)
private const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
private const val BANNER_ID = "ca-app-pub-3940256099942544/9214589741"

/** Asks for ad consent where the law needs it, then starts the ad SDK once. */
fun startAds(activity: Activity, onReady: () -> Unit) {
    val consent = UserMessagingPlatform.getConsentInformation(activity)
    var started = false
    fun begin() {
        if (started || !consent.canRequestAds()) return
        started = true
        thread {
            MobileAds.initialize(activity, InitializationConfig.Builder(APP_ID).build()) {}
            activity.runOnUiThread(onReady)
        }
    }
    consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { begin() }
    }, { begin() })
    begin()
}

fun privacyOptionsRequired(activity: Activity) =
    UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

fun showPrivacyOptions(activity: Activity) = UserMessagingPlatform.showPrivacyOptionsForm(activity) {}

@Composable
fun Banner(activity: Activity, modifier: Modifier = Modifier) {
    val width = LocalConfiguration.current.screenWidthDp
    key(width) {
        AndroidView(
            modifier = modifier.fillMaxWidth(),
            factory = {
                AdView(activity).apply {
                    val size = AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, width)
                    loadAd(BannerAdRequest.Builder(BANNER_ID, size).build(), object : AdLoadCallback<BannerAd> {
                        override fun onAdLoaded(ad: BannerAd) {}
                        override fun onAdFailedToLoad(adError: LoadAdError) {}
                    })
                }
            },
            onRelease = { it.destroy() }
        )
    }
}
