package com.bare.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VideoWallpaperControllerTest {
    @Test
    public void recognizesVideoMimeTypes() {
        assertTrue(VideoWallpaperController.isVideoMimeType("video/mp4", "clip"));
        assertTrue(VideoWallpaperController.isVideoMimeType("video/webm", "clip"));
    }

    @Test
    public void fallsBackToVideoFileExtensionWhenMimeIsMissing() {
        assertTrue(VideoWallpaperController.isVideoMimeType(null, "wallpaper.MP4"));
        assertTrue(VideoWallpaperController.isVideoMimeType("application/octet-stream", "wallpaper.m4v"));
    }

    @Test
    public void doesNotTreatImagesAsVideo() {
        assertFalse(VideoWallpaperController.isVideoMimeType("image/mp4", "wallpaper.mp4"));
        assertFalse(VideoWallpaperController.isVideoMimeType("image/jpeg", "wallpaper.jpg"));
    }
}
