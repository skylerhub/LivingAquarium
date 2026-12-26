package com.example.livingaquarium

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
        private val drawRunnable = Runnable { drawFrame() }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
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
            if (visible) { view?.running = true; drawFrame() } else view?.running = false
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
                if (surfaceHolder.surface.isValid) canvas = surfaceHolder.lockCanvas()
                if (canvas != null) view?.draw(canvas)
            } catch (_: IllegalArgumentException) {
                // Surface can disappear while Android is changing wallpapers.
            } finally {
                if (canvas != null) try { surfaceHolder.unlockCanvasAndPost(canvas) } catch (_: IllegalArgumentException) {}
            }
            if (visible) frameHandler.postDelayed(drawRunnable, if(view?.state?.wallpaperFps==20)50L else 33L)
        }
    }
}
