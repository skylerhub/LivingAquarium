package com.example.livingaquarium

import android.os.Build
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class AquariumWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = AquariumEngine()

    inner class AquariumEngine : Engine() {
        private var view: AquariumView? = null
        private var visible = false
        private val frameHandler = Handler(Looper.getMainLooper())
        private var hardwareCanvas=true
        private var nextFrame=0L
        private val drawRunnable = Runnable { drawFrame() }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            hardwareCanvas=true;nextFrame=0L
            view = AquariumView(this@AquariumWallpaperService, true).apply {
                measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
                )
                layout(0, 0, width, height)
            }
            drawFrame()
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            frameHandler.removeCallbacks(drawRunnable)
            if (visible) { nextFrame=0L;view?.running = true;view?.refreshWallpaper(); drawFrame() } else view?.running = false
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            frameHandler.removeCallbacks(drawRunnable)
            view = null
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            frameHandler.removeCallbacks(drawRunnable)
            view = null
            super.onDestroy()
        }

        private fun drawFrame() {
            frameHandler.removeCallbacks(drawRunnable)
            if (!visible || view == null) return
            var canvas: android.graphics.Canvas? = null
            try {
                if (surfaceHolder.surface.isValid) {
                    if (Build.VERSION.SDK_INT>=26 && hardwareCanvas) {
                        try { canvas=surfaceHolder.lockHardwareCanvas() }
                        catch (_:RuntimeException) { hardwareCanvas=false }
                    }
                    if (canvas==null) canvas=surfaceHolder.lockCanvas()
                }
                if (canvas != null) view?.draw(canvas)
            } catch (_: RuntimeException) {
                // Surface can disappear while Android is changing wallpapers.
            } finally {
                if (canvas != null) try { surfaceHolder.unlockCanvasAndPost(canvas) } catch (_: RuntimeException) {}
            }
            if (visible) {
                val period=1000L/(view?.state?.wallpaperFps ?: 30).coerceIn(20,60)
                val now=SystemClock.uptimeMillis()
                // Deadline pacing includes render time, and never queues multiple frames.
                nextFrame=if(nextFrame==0L)now+period else (nextFrame+period).coerceAtLeast(now+1L)
                frameHandler.postAtTime(drawRunnable,nextFrame)
            }
        }
    }
}
