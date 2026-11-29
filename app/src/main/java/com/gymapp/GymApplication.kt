package com.gymapp

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.gymapp.data.DevDemoSeeder
import com.gymapp.data.GymDatabase
import com.gymapp.data.OffsetAppClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GymApplication : Application(), ImageLoaderFactory {
    val database: GymDatabase by lazy { GymDatabase.getInstance(this) }
    val appClock: OffsetAppClock by lazy { OffsetAppClock() }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // El flavor dev arranca con datos demo; la app principal arranca limpia (sólo rutinas y catálogo).
        if (BuildConfig.FLAVOR == "dev") {
            appScope.launch {
                database.seedIfEmpty()
                val dao = database.gymDao()
                if (dao.countWorkouts() == 0) DevDemoSeeder.reseed(dao)
            }
        }
    }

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