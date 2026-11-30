package com.briq.cinema.player.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Media3 [BitmapLoader] backed by Coil 3 so session metadata and persistent media notifications
 * reuse the app's OkHttp/Coil image pipeline safely off the main thread.
 */
@OptIn(UnstableApi::class)
class CoilBitmapLoader(context: Context) : BitmapLoader {

    private val appContext = context.applicationContext
    private val loaderScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/", ignoreCase = true)
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        if (data.isEmpty()) {
            future.setException(IllegalArgumentException("Empty bitmap byte array"))
            return future
        }

        val job = loaderScope.launch {
            try {
                val decoded = BitmapFactory.decodeByteArray(data, 0, data.size)
                    ?: executeCoilRequest(data)
                if (decoded != null) {
                    future.set(decoded)
                } else {
                    future.setException(IllegalArgumentException("Unable to decode bitmap bytes"))
                }
            } catch (cancelled: CancellationException) {
                future.cancel(false)
            } catch (t: Throwable) {
                future.setException(t)
            }
        }

        future.addListener(
            {
                if (future.isCancelled) {
                    job.cancel()
                }
            },
            MoreExecutors.directExecutor(),
        )
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val rawUri = uri.toString().trim()
        if (rawUri.isEmpty()) {
            future.setException(IllegalArgumentException("Empty bitmap URI"))
            return future
        }

        val job = loaderScope.launch {
            try {
                val bitmap = executeCoilRequest(uri)
                if (bitmap != null) {
                    future.set(bitmap)
                } else {
                    future.setException(IllegalStateException("Coil returned no bitmap for $uri"))
                }
            } catch (cancelled: CancellationException) {
                future.cancel(false)
            } catch (t: Throwable) {
                future.setException(t)
            }
        }

        future.addListener(
            {
                if (future.isCancelled) {
                    job.cancel()
                }
            },
            MoreExecutors.directExecutor(),
        )
        return future
    }

    suspend fun loadArtworkBitmap(url: String): Bitmap? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        return runCatching { executeCoilRequest(trimmed) }.getOrNull()
    }

    private suspend fun executeCoilRequest(data: Any): Bitmap? {
        val request = ImageRequest.Builder(appContext)
            .data(data)
            .allowHardware(false)
            .size(MAX_ARTWORK_PX)
            .build()

        return when (val result = SingletonImageLoader.get(appContext).execute(request)) {
            is SuccessResult -> result.image.toBitmap()
            is ErrorResult -> throw result.throwable
        }
    }

    private companion object {
        const val MAX_ARTWORK_PX = 512
    }
}
