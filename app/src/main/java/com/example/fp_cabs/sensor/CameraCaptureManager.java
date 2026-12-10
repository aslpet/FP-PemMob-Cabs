package com.example.fp_cabs.sensor;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.example.fp_cabs.data.local.TripPhotoEntity;
import com.example.fp_cabs.data.repository.PhotoRepository;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.ResultCallback;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;

/**
 * Hardware Sensor 3: CameraX Preview + ImageCapture manager saving private JPEGs and Room metadata.
 */
public final class CameraCaptureManager {
    private final Context appContext;
    private final PhotoRepository photoRepository;
    private final AppExecutors executors;

    @Nullable
    private ProcessCameraProvider cameraProvider;
    @Nullable
    private ImageCapture imageCapture;
    private int lensFacing = CameraSelector.LENS_FACING_BACK;
    private int flashMode = ImageCapture.FLASH_MODE_AUTO;
    private int bindGeneration = 0;

    public CameraCaptureManager(
            @NonNull Context context,
            @NonNull PhotoRepository photoRepository,
            @NonNull AppExecutors executors
    ) {
        this.appContext = context.getApplicationContext();
        this.photoRepository = photoRepository;
        this.executors = executors;
    }

    public int getFlashMode() {
        return flashMode;
    }

    public int getLensFacing() {
        return lensFacing;
    }

    public void bindCamera(
            @NonNull LifecycleOwner lifecycleOwner,
            @NonNull PreviewView previewView,
            @NonNull ResultCallback<Boolean> callback
    ) {
        final int gen = ++bindGeneration;
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(appContext);
        future.addListener(() -> {
            if (gen != bindGeneration) {
                return;
            }
            try {
                cameraProvider = future.get();
                rebindUseCases(lifecycleOwner, previewView);
                callback.onSuccess(Boolean.TRUE);
            } catch (Exception e) {
                callback.onError(e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal membuka kamera.");
            }
        }, ContextCompat.getMainExecutor(appContext));
    }

    public void toggleLensFacing(@NonNull LifecycleOwner lifecycleOwner, @NonNull PreviewView previewView) {
        if (cameraProvider == null) return;
        int nextFacing = (lensFacing == CameraSelector.LENS_FACING_BACK)
                ? CameraSelector.LENS_FACING_FRONT
                : CameraSelector.LENS_FACING_BACK;
        CameraSelector nextSelector = new CameraSelector.Builder()
                .requireLensFacing(nextFacing)
                .build();
        try {
            if (!cameraProvider.hasCamera(nextSelector)) {
                return;
            }
            lensFacing = nextFacing;
            rebindUseCases(lifecycleOwner, previewView);
        } catch (Exception ignored) {
        }
    }

    public int cycleFlashMode() {
        if (flashMode == ImageCapture.FLASH_MODE_AUTO) {
            flashMode = ImageCapture.FLASH_MODE_ON;
        } else if (flashMode == ImageCapture.FLASH_MODE_ON) {
            flashMode = ImageCapture.FLASH_MODE_OFF;
        } else {
            flashMode = ImageCapture.FLASH_MODE_AUTO;
        }
        if (imageCapture != null) {
            imageCapture.setFlashMode(flashMode);
        }
        return flashMode;
    }

    private void rebindUseCases(@NonNull LifecycleOwner lifecycleOwner, @NonNull PreviewView previewView) {
        if (cameraProvider == null) return;
        cameraProvider.unbindAll();

        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        imageCapture = new ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(flashMode)
                .build();

        CameraSelector selector = new CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build();
        try {
            if (!cameraProvider.hasCamera(selector)) {
                int fallbackFacing = (lensFacing == CameraSelector.LENS_FACING_BACK)
                        ? CameraSelector.LENS_FACING_FRONT
                        : CameraSelector.LENS_FACING_BACK;
                CameraSelector fallbackSelector = new CameraSelector.Builder()
                        .requireLensFacing(fallbackFacing)
                        .build();
                if (cameraProvider.hasCamera(fallbackSelector)) {
                    lensFacing = fallbackFacing;
                    selector = fallbackSelector;
                }
            }
        } catch (Exception ignored) {
        }

        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture);
    }

    public void capturePhoto(
            @NonNull String uid,
            @NonNull String itineraryId,
            int dayNumber,
            @Nullable String stopId,
            @NonNull String stopName,
            double lat,
            double lng,
            @NonNull ResultCallback<TripPhotoEntity> callback
    ) {
        if (imageCapture == null) {
            callback.onError("Kamera belum siap.");
            return;
        }
        File outputFile = photoRepository.createOutputPhotoFile(uid, itineraryId);
        ImageCapture.OutputFileOptions outputOptions =
                new ImageCapture.OutputFileOptions.Builder(outputFile).build();

        imageCapture.takePicture(
                outputOptions,
                executors.io(),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                        photoRepository.saveCapturedPhoto(
                                uid,
                                itineraryId,
                                dayNumber,
                                stopId,
                                stopName,
                                outputFile.getAbsolutePath(),
                                lat,
                                lng,
                                callback
                        );
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        executors.runOnMain(() -> callback.onError(
                                exception.getLocalizedMessage() != null
                                        ? exception.getLocalizedMessage()
                                        : "Gagal mengambil foto."
                        ));
                    }
                }
        );
    }

    public void unbind() {
        bindGeneration++;
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        imageCapture = null;
    }
}
