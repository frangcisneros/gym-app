package com.gymapp

import android.app.Application
import android.os.StrictMode
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.gymapp.data.GymDatabase
import com.gymapp.data.OffsetAppClock

class GymApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        // Solo debug: evidencia de I/O (Room) en el hilo principal durante el E2E.
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build()
            )
        }
        super.onCreate()
        com.gymapp.data.UsageLogger.warmUp(this)
    }

    val database: GymDatabase by lazy { GymDatabase.getInstance(this) }
    val appClock: OffsetAppClock by lazy { OffsetAppClock() }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
}