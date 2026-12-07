# Scrub

Scrub is an Android app that removes hidden metadata from images before you share them. It works on your device and creates a clean copy. Embedded metadata can include camera details, C2PA Content Credentials, and prompts saved by tools such as ComfyUI.

## Use Scrub

1. Pick one or more images in Scrub, or choose **Share → Scrub** from your gallery.
2. Review the metadata Scrub found for each image.
3. Share the cleaned copies with another app or save them to `Pictures/Scrub`.

Scrub cleans JPEG, PNG, and WebP files without re-encoding their pixels. For other formats your device can decode, such as HEIC and AVIF, it creates a JPEG or PNG copy. Watermarks embedded in the pixels remain visible or detectable after cleaning.

## Run locally

Open the project in Android Studio, sync Gradle, and run the `app` module on a device or emulator with Android 9 (API 28) or later.
