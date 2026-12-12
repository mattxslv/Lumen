package dev.odinportal.lumen.home.ui

import android.media.MediaPlayer
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Exposes Lumen's default animated backdrop (`selene-background.mp4`) as an Android Live Wallpaper
 * so it can be applied to the lock screen (and/or home screen) via Android's wallpaper picker.
 * Playback is muted, center-cropped to fill any orientation, and paused whenever the surface is hidden.
 */
class LumenBackdropWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = BackdropEngine()

    private inner class BackdropEngine : Engine() {
        private var player: MediaPlayer? = null
        private var prepared = false
        private var visibleNow = false

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            startPlayer(holder)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            player?.setSurface(holder.surface)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            visibleNow = visible
            val current = player ?: return
            if (!prepared) return
            runCatching {
                if (visible) {
                    if (!current.isPlaying) current.start()
                } else {
                    if (current.isPlaying) current.pause()
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            releasePlayer()
            super.onDestroy()
        }

        private fun startPlayer(holder: SurfaceHolder) {
            releasePlayer()
            val mp = MediaPlayer()
            try {
                assets.openFd(ASSET_VIDEO_PATH).use { afd ->
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                mp.setSurface(holder.surface)
                mp.isLooping = true
                mp.setVolume(0f, 0f)
                mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                mp.setOnPreparedListener { ready ->
                    prepared = true
                    if (visibleNow || isVisible) {
                        runCatching { ready.start() }
                    } else {
                        // Decode the first frame so the lock screen isn't black before becoming visible
                        runCatching { ready.seekTo(0) }
                    }
                }
                mp.setOnErrorListener { _, _, _ ->
                    releasePlayer()
                    true
                }
                mp.prepareAsync()
                player = mp
            } catch (_: Exception) {
                runCatching { mp.release() }
            }
        }

        private fun releasePlayer() {
            prepared = false
            val current = player ?: return
            player = null
            runCatching {
                if (current.isPlaying) current.stop()
            }
            runCatching { current.release() }
        }
    }

    companion object {
        const val ASSET_VIDEO_PATH = "third_party/backdrop/selene-background.mp4"
    }
}
