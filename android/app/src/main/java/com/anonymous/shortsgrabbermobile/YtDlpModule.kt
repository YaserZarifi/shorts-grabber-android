package com.shortsgrabbermobile

import android.content.Intent
import com.facebook.react.bridge.*
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.ffmpeg.FFmpeg
import java.io.File
import java.util.concurrent.Executors

class YtDlpModule(reactContext: ReactApplicationContext) :
    ReactContextBaseJavaModule(reactContext) {

    override fun getName() = "YtDlp"

    private val executor = Executors.newSingleThreadExecutor() // serialize downloads for now
    private var initialized = false

    @ReactMethod
    fun initialize(promise: Promise) {
        try {
            if (!initialized) {
                YoutubeDL.getInstance().init(reactApplicationContext)
                FFmpeg.getInstance().init(reactApplicationContext)
                initialized = true
            }
            promise.resolve(true)
        } catch (e: Exception) {
            promise.reject("INIT_FAILED", e)
        }
    }

    // List a channel's shorts. Returns raw JSON string; parse it on the JS side.
    @ReactMethod
    fun listShorts(channelUrl: String, promise: Promise) {
        executor.execute {
            try {
                val request = YoutubeDLRequest(channelUrl)
                request.addOption("--flat-playlist")
                request.addOption("-J") // dump JSON instead of printing per-line
                val info = YoutubeDL.getInstance().getInfo(request)
                promise.resolve(info.toString()) // adjust below once you inspect the real shape
            } catch (e: Exception) {
                promise.reject("LIST_FAILED", e)
            }
        }
    }

    @ReactMethod
    fun startDownload(videoId: String, title: String, quality: String, jobId: String, promise: Promise) {
        executor.execute {
            try {
                val outDir = File(
                    reactApplicationContext.getExternalFilesDir(null),
                    "YouTubeShorts"
                )
                outDir.mkdirs()

                val fmt = when (quality) {
                    "1080p" -> "bv*[height<=1080]+ba/b[height<=1080]"
                    "720p" -> "bv*[height<=720]+ba/b[height<=720]"
                    "480p" -> "bv*[height<=480]+ba/b[height<=480]"
                    "audio" -> "ba/b"
                    else -> "bv*+ba/b"
                }

                val request = YoutubeDLRequest("https://www.youtube.com/shorts/$videoId")
                request.addOption("-f", fmt)
                request.addOption("-o", "${outDir.absolutePath}/%(title)s [%(id)s].%(ext)s")
                request.addOption("--merge-output-format", "mp4")

                reactApplicationContext.startForegroundService(
                    Intent(reactApplicationContext, DownloadForegroundService::class.java)
                        .putExtra("title", title)
                )

                YoutubeDL.getInstance().execute(request, jobId) { progress, etaSeconds, _ ->
                    DownloadForegroundService.updateProgress(
                        reactApplicationContext, title, progress, etaSeconds
                    )
                    sendEvent("YtDlpProgress", Arguments.createMap().apply {
                        putString("jobId", jobId)
                        putDouble("progress", progress.toDouble())
                        putDouble("eta", etaSeconds.toDouble())
                    })
                }

                DownloadForegroundService.finish(reactApplicationContext)
                sendEvent("YtDlpDone", Arguments.createMap().apply {
                    putString("jobId", jobId)
                    putString("status", "done")
                })
                promise.resolve(true)
            } catch (e: Exception) {
                DownloadForegroundService.finish(reactApplicationContext)
                sendEvent("YtDlpDone", Arguments.createMap().apply {
                    putString("jobId", jobId)
                    putString("status", "error")
                    putString("error", e.message)
                })
                promise.reject("DOWNLOAD_FAILED", e)
            }
        }
    }

    @ReactMethod
    fun cancelDownload(jobId: String, promise: Promise) {
        try {
            YoutubeDL.getInstance().destroyProcessById(jobId)
            promise.resolve(true)
        } catch (e: Exception) {
            promise.reject("CANCEL_FAILED", e)
        }
    }

    private fun sendEvent(name: String, params: WritableMap) {
        reactApplicationContext
            .getJSModule(com.facebook.react.modules.core.DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
            .emit(name, params)
    }
}
