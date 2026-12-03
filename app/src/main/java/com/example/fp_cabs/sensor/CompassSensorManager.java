package com.example.fp_cabs.sensor;

import android.content.Context;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.domain.GeoGeometryUtils;

/**
 * Hardware Sensor 2: Accelerometer + Magnetometer compass calculating True North azimuth.
 */
public final class CompassSensorManager implements SensorEventListener {
    public interface CompassListener {
        void onAzimuthChanged(float azimuthDeg);
    }

    private static final float SENSOR_LOW_PASS_ALPHA = 0.2f;
    private static final float CIRCULAR_SMOOTH_ALPHA = 0.18f;
    private static final float MIN_DELTA_DEGREES = 1.5f;

    @Nullable
    private final SensorManager sensorManager;
    @Nullable
    private final Sensor accelerometer;
    @Nullable
    private final Sensor magnetometer;

    private final float[] gravity = new float[3];
    private final float[] geomagnetic = new float[3];
    private final float[] rotationMatrix = new float[9];
    private final float[] inclinationMatrix = new float[9];
    private final float[] orientation = new float[3];

    private boolean hasGravity = false;
    private boolean hasGeomagnetic = false;
    private float currentSmoothedDeg = 0f;
    private float lastReportedDeg = -999f;
    private float declinationDeg = 0f;

    @Nullable
    private CompassListener listener;

    public CompassSensorManager(@NonNull Context context) {
        this.sensorManager = (SensorManager) context.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (this.sensorManager != null) {
            this.accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            this.magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        } else {
            this.accelerometer = null;
            this.magnetometer = null;
        }
    }

    public boolean isHardwareAvailable() {
        return accelerometer != null && magnetometer != null;
    }

    public void updateLocationForDeclination(double lat, double lng, double altitudeMeters) {
        GeomagneticField field = new GeomagneticField(
                (float) lat,
                (float) lng,
                (float) altitudeMeters,
                System.currentTimeMillis()
        );
        this.declinationDeg = field.getDeclination();
    }

    public void start(@NonNull CompassListener listener) {
        this.listener = listener;
        if (sensorManager == null || !isHardwareAvailable()) {
            return;
        }
        hasGravity = false;
        hasGeomagnetic = false;
        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        sensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI);
    }

    public void stop() {
        this.listener = null;
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            lowPass(event.values, gravity, hasGravity);
            hasGravity = true;
        } else if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            lowPass(event.values, geomagnetic, hasGeomagnetic);
            hasGeomagnetic = true;
        }

        if (hasGravity && hasGeomagnetic) {
            boolean success = SensorManager.getRotationMatrix(rotationMatrix, inclinationMatrix, gravity, geomagnetic);
            if (success) {
                SensorManager.getOrientation(rotationMatrix, orientation);
                float azimuthRad = orientation[0];
                float magneticDeg = (float) Math.toDegrees(azimuthRad);
                float trueNorthDeg = ((magneticDeg + declinationDeg) % 360f + 360f) % 360f;

                if (lastReportedDeg < 0f) {
                    currentSmoothedDeg = trueNorthDeg;
                    lastReportedDeg = currentSmoothedDeg;
                    if (listener != null) {
                        listener.onAzimuthChanged(currentSmoothedDeg);
                    }
                } else {
                    currentSmoothedDeg = GeoGeometryUtils.smoothAzimuth(
                            currentSmoothedDeg, trueNorthDeg, CIRCULAR_SMOOTH_ALPHA
                    );
                    float diff = Math.abs(GeoGeometryUtils.shortestAngleDelta(lastReportedDeg, currentSmoothedDeg));
                    if (diff >= MIN_DELTA_DEGREES) {
                        lastReportedDeg = currentSmoothedDeg;
                        if (listener != null) {
                            listener.onAzimuthChanged(currentSmoothedDeg);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // No-op
    }

    private void lowPass(float[] input, float[] output, boolean initialized) {
        if (!initialized) {
            System.arraycopy(input, 0, output, 0, Math.min(input.length, output.length));
            return;
        }
        for (int i = 0; i < output.length; i++) {
            output[i] = output[i] + SENSOR_LOW_PASS_ALPHA * (input[i] - output[i]);
        }
    }
}
