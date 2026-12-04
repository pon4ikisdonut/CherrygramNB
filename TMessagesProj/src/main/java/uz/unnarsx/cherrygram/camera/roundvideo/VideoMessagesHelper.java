package uz.unnarsx.cherrygram.camera.roundvideo;

import android.graphics.SurfaceTexture;
import android.util.Range;

import org.telegram.ui.Components.InstantCameraView;
import org.telegram.ui.Components.InstantCameraView2;

import uz.unnarsx.cherrygram.camera.CameraXController;
import uz.unnarsx.cherrygram.core.configs.CherrygramCameraConfig;

public class VideoMessagesHelper {

    public static final float CIRCLE_MIN_TOP_MARGIN_DP = 16f;
    public static final float ZOOM_SLIDER_MIN_GAP_DP = 12f;
    public static final float CIRCLE_MIN_FIT_SCALE = 0.5f;

    public CameraXController cameraXController;

    public static boolean isCamera60Fps() {
        return CherrygramCameraConfig.INSTANCE.getCameraXFpsRange() == CherrygramCameraConfig.CameraXFpsRange60;
    }

    public static Range<Integer> getCameraXFpsRange() {
        return isCamera60Fps() ? new Range<>(60, 60) : new Range<>(30, 30);
    }

    public void createSingleCameraX(InstantCameraView instantCameraView, final SurfaceTexture surfaceTexture) {
    }

    public void createDualCameraX(InstantCameraView instantCameraView, final SurfaceTexture[] surfaceTextures) {
    }

    public void switchCameraX(InstantCameraView instantCameraView) {
    }

    public void destroyCameraX(InstantCameraView instantCameraView) {
    }

    public void prepareCameraSwitch(InstantCameraView2 instantCameraView) {
    }

    public void setZoom(float zoom) {
    }

    public boolean createFlashConfigurator(InstantCameraView instantCameraView) {
        return false;
    }

    public boolean createFlashConfigurator(InstantCameraView2 instantCameraView) {
        return false;
    }

    public void checkFlash(InstantCameraView instantCameraView) {
    }

    public void checkFlash(InstantCameraView2 instantCameraView) {
    }

    public void updateCameraXFlash(InstantCameraView instantCameraView) {
    }

    public void showExposureControls(InstantCameraView instantCameraView, boolean show) {
    }

    public void showExposureControls(InstantCameraView2 instantCameraView, boolean show) {
    }

    public int getSliderW() {
        return 0;
    }

    public int getSliderH() {
        return 0;
    }

    public int getSliderBM() {
        return 0;
    }
}
