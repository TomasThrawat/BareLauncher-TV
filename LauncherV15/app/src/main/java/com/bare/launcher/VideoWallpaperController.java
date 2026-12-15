package com.bare.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.Surface;
import android.view.TextureView;
import android.widget.ImageView;

import java.io.IOException;
import java.util.Locale;

/** Plays a user-selected video behind the launcher's normal view hierarchy. */
final class VideoWallpaperController implements TextureView.SurfaceTextureListener {

    interface ToastFn { void show(String message); }

    private final Activity host;
    private final SharedPreferences prefs;
    private final String prefKeyUri;
    private final TextureView videoView;
    private final ImageView imageFront;
    private final ImageView imageBack;
    private final Runnable onFailure;
    private final ToastFn toastFn;

    private MediaPlayer player;
    private Surface surface;
    private Uri currentUri;
    private boolean prepared;
    private boolean resumed = true;
    private boolean destroyed;

    VideoWallpaperController(Activity host, SharedPreferences prefs, String prefKeyUri,
                             TextureView videoView, ImageView imageFront, ImageView imageBack,
                             Runnable onFailure, ToastFn toastFn) {
        this.host = host;
        this.prefs = prefs;
        this.prefKeyUri = prefKeyUri;
        this.videoView = videoView;
        this.imageFront = imageFront;
        this.imageBack = imageBack;
        this.onFailure = onFailure;
        this.toastFn = toastFn;
        videoView.setSurfaceTextureListener(this);
    }

    /** True when the stored wallpaper is a video; starts it and consumes the load. */
    boolean loadStored() {
        String stored = prefs.getString(prefKeyUri, null);
        if (stored == null) return false;
        Uri uri = Uri.parse(stored);
        if (!isVideoUri(host, uri)) return false;
        applyFromUri(uri);
        return true;
    }

    static boolean isVideoUri(Context context, Uri uri) {
        if (context == null || uri == null) return false;
        String mime = null;
        try { mime = context.getContentResolver().getType(uri); }
        catch (RuntimeException ignored) { /* use the filename when providers omit MIME */ }
        return isVideoMimeType(mime, uri.getLastPathSegment());
    }

    /** Pure MIME/extension rule, kept package-visible for JVM tests. */
    static boolean isVideoMimeType(String mimeType, String fileName) {
        String mime = mimeType == null ? "" : mimeType.toLowerCase(Locale.ROOT);
        if (mime.startsWith("video/")) return true;
        if (mime.startsWith("image/")) return false;
        if (fileName == null) return false;
        String name = fileName.toLowerCase(Locale.ROOT);
        return name.endsWith(".mp4") || name.endsWith(".m4v")
                || name.endsWith(".3gp") || name.endsWith(".webm")
                || name.endsWith(".mkv") || name.endsWith(".mov");
    }

    void applyFromUri(Uri uri) {
        if (destroyed || uri == null) return;
        currentUri = uri;
        releasePlayer();
        imageFront.setVisibility(android.view.View.GONE);
        imageBack.setVisibility(android.view.View.GONE);
        videoView.setVisibility(android.view.View.VISIBLE);
        if (videoView.isAvailable()) startPlayback(uri);
    }

    /** Stop video and hand the background layer back to the image controller. */
    void stopAndClear() {
        currentUri = null;
        releasePlayer();
        videoView.setVisibility(android.view.View.GONE);
        imageFront.setVisibility(android.view.View.VISIBLE);
        imageBack.setVisibility(android.view.View.VISIBLE);
        prefs.edit().remove(prefKeyUri).apply();
    }

    void onPause() {
        resumed = false;
        MediaPlayer current = player;
        if (current != null && prepared) {
            try { if (current.isPlaying()) current.pause(); }
            catch (IllegalStateException ignored) { /* player is already shutting down */ }
        }
    }

    void onResume() {
        resumed = true;
        MediaPlayer current = player;
        if (current != null && prepared) {
            try { if (!current.isPlaying()) current.start(); }
            catch (IllegalStateException e) { failPlayback(current, currentUri); }
        }
    }

    void onDestroy() {
        destroyed = true;
        currentUri = null;
        releasePlayer();
        videoView.setSurfaceTextureListener(null);
    }

    private void startPlayback(Uri uri) {
        if (destroyed || uri == null || !videoView.isAvailable()) return;
        SurfaceTexture texture = videoView.getSurfaceTexture();
        if (texture == null) return;

        releasePlayer();
        final MediaPlayer created = new MediaPlayer();
        player = created;
        try {
            surface = new Surface(texture);
            created.setSurface(surface);
            created.setDataSource(host, uri);
            created.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);
            created.setLooping(true);
            created.setVolume(0f, 0f);
            created.setOnPreparedListener(mp -> {
                if (!isCurrent(mp, uri)) return;
                prepared = true;
                try {
                    mp.setLooping(true);
                    mp.setVolume(0f, 0f);
                    if (resumed) mp.start();
                    prefs.edit().putString(prefKeyUri, uri.toString()).apply();
                } catch (IllegalStateException e) {
                    failPlayback(mp, uri);
                }
            });
            created.setOnErrorListener((mp, what, extra) -> {
                failPlayback(mp, uri);
                return true;
            });
            created.prepareAsync();
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            failPlayback(created, uri);
        }
    }

    private boolean isCurrent(MediaPlayer candidate, Uri uri) {
        return !destroyed && player == candidate && currentUri != null && currentUri.equals(uri);
    }

    private void failPlayback(MediaPlayer failedPlayer, Uri failedUri) {
        if (player != failedPlayer || destroyed) return;
        boolean wasStored = failedUri != null
                && failedUri.toString().equals(prefs.getString(prefKeyUri, null));
        currentUri = null;
        releasePlayer();
        videoView.setVisibility(android.view.View.GONE);
        imageFront.setVisibility(android.view.View.VISIBLE);
        imageBack.setVisibility(android.view.View.VISIBLE);
        if (wasStored) prefs.edit().remove(prefKeyUri).apply();
        if (toastFn != null) toastFn.show(host.getString(R.string.toast_wallpaper_video_failed));
        if (onFailure != null) onFailure.run();
    }

    private void releasePlayer() {
        MediaPlayer old = player;
        player = null;
        prepared = false;
        if (old != null) {
            try { old.setOnPreparedListener(null); } catch (RuntimeException ignored) {}
            try { old.setOnErrorListener(null); } catch (RuntimeException ignored) {}
            try { old.release(); } catch (RuntimeException ignored) {}
        }
        Surface oldSurface = surface;
        surface = null;
        if (oldSurface != null) {
            try { oldSurface.release(); } catch (RuntimeException ignored) {}
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        if (currentUri != null && player == null) startPlayback(currentUri);
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) { }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        releasePlayer();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture surface) { }
}
