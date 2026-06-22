/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.wallpaper.util.wallpaperconnection

import android.app.WallpaperColors
import android.app.wallpaper.WallpaperDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Rect
import android.graphics.RectF
import android.os.Binder
import android.os.IBinder
import android.os.RemoteException
import android.service.wallpaper.IWallpaperConnection
import android.service.wallpaper.IWallpaperEngine
import android.service.wallpaper.IWallpaperService
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.WindowManager
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination
import com.android.wallpaper.picker.customization.shared.model.WallpaperDestination.Companion.toSetWallpaperFlags
import com.android.wallpaper.picker.data.WallpaperModel.LiveWallpaperModel
import com.android.wallpaper.util.toDescription
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Utility class to connect to a live wallpaper service "headlessly" to apply it and retrieve its
 * [WallpaperDescription].
 *
 * "Headless" means we bind to the [WallpaperService] and instantiate its engine without attaching
 * it to a visible window or surface. This allows us to trigger [IWallpaperEngine.onApplyWallpaper]
 * to let the live wallpaper apply its settings and return its description, enabling a "one-click"
 * set wallpaper flow that bypasses the full preview activity.
 */
@Singleton
open class HeadlessWallpaperConnector
@Inject
constructor(@ApplicationContext private val context: Context) {
    companion object {
        private const val TAG = "HeadlessWallpaperConn"
        private const val BIND_TIMEOUT_MS = 5000L
    }

    /**
     * Connects to the live wallpaper service, applies the wallpaper headlessly, and returns its
     * description.
     *
     * This method executes in three clear steps: a. Create/Initiate the connection
     * ([ApplyWallpaperConnection.connect]). b. Call apply wallpaper
     * ([ApplyWallpaperConnection.apply]). c. Clear/Disconnect the connection
     * ([ApplyWallpaperConnection.disconnect]) in a [finally] block to prevent leaks.
     */
    open suspend fun applyWallpaper(
        wallpaperModel: LiveWallpaperModel,
        destination: WallpaperDestination,
    ): WallpaperDescription? {
        val intent =
            Intent(WallpaperService.SERVICE_INTERFACE)
                .setClassName(
                    wallpaperModel.liveWallpaperData.systemWallpaperInfo.packageName,
                    wallpaperModel.liveWallpaperData.systemWallpaperInfo.serviceName,
                )

        val connection = ApplyWallpaperConnection(context, wallpaperModel, destination)

        return withTimeoutOrNull(BIND_TIMEOUT_MS) {
            try {
                // a. Create/Initiate the connection
                val success = connection.connect(intent)
                if (!success) {
                    Log.w(TAG, "Failed to bind to wallpaper service")
                    return@withTimeoutOrNull null
                }

                // b. Call apply wallpaper
                val description = connection.apply()
                description
            } catch (e: Exception) {
                Log.w(TAG, "Error during headless wallpaper application", e)
                null
            } finally {
                // c. Clear the connection
                connection.disconnect()
            }
        }
    }

    /**
     * A [ServiceConnection] and [IWallpaperConnection] implementation that handles the lifecycle of
     * the headless connection to the live wallpaper service.
     *
     * It uses [CompletableDeferred] to expose sequential, suspendable methods for connecting and
     * applying the wallpaper, hiding the complex asynchronous binder callbacks.
     */
    private class ApplyWallpaperConnection(
        private val context: Context,
        private val wallpaperModel: LiveWallpaperModel,
        private val destination: WallpaperDestination,
    ) : ServiceConnection, IWallpaperConnection.Stub() {

        private val serviceDeferred = CompletableDeferred<Unit>()
        private val engineDeferred = CompletableDeferred<Unit>()

        @Volatile private var service: IWallpaperService? = null
        @Volatile private var engine: IWallpaperEngine? = null
        private val token = Binder()

        private val lock = Any()
        private var bound = false
        private var cleanedUp = false

        /**
         * Binds to the service and suspends until the connection is established
         * ([onServiceConnected]). Returns true if successful.
         */
        suspend fun connect(intent: Intent): Boolean {
            synchronized(lock) {
                if (cleanedUp) return false
                bound =
                    context.bindService(
                        intent,
                        this,
                        Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT,
                    )
                if (!bound) return false
            }

            return try {
                serviceDeferred.await()
                true
            } catch (e: Exception) {
                false
            }
        }

        /**
         * Requests engine creation and suspends until the engine is attached ([attachEngine]) and
         * the wallpaper is applied, returning the [WallpaperDescription].
         */
        suspend fun apply(): WallpaperDescription? {
            val serviceLocal =
                synchronized(lock) {
                    if (cleanedUp) return null
                    service
                } ?: return null

            try {
                val metrics = context.resources.displayMetrics
                val reqWidth = metrics.widthPixels
                val reqHeight = metrics.heightPixels

                // Attach to the service to request engine creation.
                serviceLocal.attach(
                    this,
                    token,
                    WindowManager.LayoutParams.TYPE_APPLICATION_MEDIA,
                    true, // isPreview
                    reqWidth,
                    reqHeight,
                    Rect(0, 0, 0, 0),
                    0, // displayId
                    destination.toSetWallpaperFlags(),
                    null, // wallpaperInfo
                    wallpaperModel.toDescription(),
                )
            } catch (e: RemoteException) {
                Log.w(TAG, "Error calling attach on wallpaper service", e)
                return null
            }

            // Wait for attachEngine callback
            try {
                engineDeferred.await()
            } catch (e: Exception) {
                return null
            }

            val engineLocal =
                synchronized(lock) {
                    if (cleanedUp) return null
                    engine
                } ?: return null

            return try {
                engineLocal.onApplyWallpaper(destination.toSetWallpaperFlags())
            } catch (e: RemoteException) {
                Log.w(TAG, "Error calling onApplyWallpaper on engine", e)
                null
            }
        }

        /**
         * Disconnects the service, destroys the engine, and cleans up all resources. Safe to call
         * multiple times or concurrently.
         */
        fun disconnect() {
            val (engineToDestroy, serviceToDetach, shouldUnbind) =
                synchronized(lock) {
                    if (cleanedUp) return
                    cleanedUp = true

                    // Cancel deferreds to resume any active suspend waiters with cancellation
                    serviceDeferred.cancel()
                    engineDeferred.cancel()

                    val e = engine
                    engine = null
                    val s = service
                    service = null
                    val u = bound
                    bound = false
                    Triple(e, s, u)
                }

            engineToDestroy?.let {
                try {
                    it.destroy()
                } catch (e: RemoteException) {
                    Log.w(TAG, "Error destroying engine", e)
                }
            }
            serviceToDetach?.let {
                try {
                    it.detach(token)
                } catch (e: RemoteException) {
                    Log.w(TAG, "Error detaching service", e)
                }
            }
            if (shouldUnbind) {
                try {
                    context.unbindService(this)
                } catch (e: IllegalArgumentException) {
                    // Already unbound or failed to bind
                }
            }
        }

        // --- ServiceConnection Callbacks ---

        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            synchronized(lock) {
                if (cleanedUp) return
                service = IWallpaperService.Stub.asInterface(binder)
            }
            serviceDeferred.complete(Unit)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            Log.w(TAG, "Service disconnected: $name")
            serviceDeferred.completeExceptionally(IOException("Service disconnected"))
            engineDeferred.completeExceptionally(IOException("Service disconnected"))
            disconnect()
        }

        override fun onNullBinding(name: ComponentName) {
            Log.e(TAG, "Binding was null for service: $name")
            serviceDeferred.completeExceptionally(IOException("Null binding"))
            disconnect()
        }

        override fun onBindingDied(name: ComponentName) {
            Log.e(TAG, "Binding died for service: $name")
            serviceDeferred.completeExceptionally(IOException("Binding died"))
            engineDeferred.completeExceptionally(IOException("Binding died"))
            disconnect()
        }

        // --- IWallpaperConnection Callbacks ---

        override fun attachEngine(engine: IWallpaperEngine?, displayId: Int) {
            val shouldDestroy =
                synchronized(lock) {
                    if (cleanedUp) {
                        true
                    } else {
                        this.engine = engine
                        false
                    }
                }
            if (shouldDestroy) {
                engine?.destroy()
                return
            }
            if (engine != null) {
                engineDeferred.complete(Unit)
            } else {
                engineDeferred.completeExceptionally(IOException("Engine was null"))
            }
        }

        override fun engineShown(engine: IWallpaperEngine?) {
            // No-op for headless
        }

        override fun onLocalWallpaperColorsChanged(
            area: RectF?,
            colors: WallpaperColors?,
            displayId: Int,
        ) {}

        override fun onWallpaperColorsChanged(
            colors: WallpaperColors?,
            displayId: Int,
            persistedColors: WallpaperColors?,
        ) {}
    }
}
