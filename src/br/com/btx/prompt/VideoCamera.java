package br.com.btx.prompt;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaRecorder;
import android.os.Handler;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

/**
 * Câmera (Camera2) com pré-visualização em um TextureView e gravação em MP4 via MediaRecorder.
 * O texto do teleprompter fica em outra View por cima da pré-visualização, então não entra no vídeo.
 * Todos os callbacks rodam na thread principal.
 */
final class VideoCamera implements TextureView.SurfaceTextureListener {
    interface Listener { void onCameraError(String message); }

    private final Context context;
    private final TextureView view;
    private final Handler handler;
    private final Listener listener;
    private final CameraManager manager;

    private boolean wanted, front = true, opening;
    private int displayRotation, sessionGeneration;
    private String cameraId;
    private int sensorOrientation;
    private Size previewSize;
    private CameraDevice device;
    private CameraCaptureSession session;
    private Surface previewSurface;
    private MediaRecorder recorder;
    private File recorderFile;

    VideoCamera(Context context, TextureView view, Handler handler, Listener listener) {
        this.context = context;
        this.view = view;
        this.handler = handler;
        this.listener = listener;
        this.manager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        view.setSurfaceTextureListener(this);
    }

    boolean isReady() { return device != null && session != null && recorder == null; }

    boolean isFront() { return front; }

    /** Abre a câmera (frontal ou traseira). Pode ser chamado de novo para trocar de câmera. */
    void open(boolean useFront, int rotation) {
        displayRotation = rotation;
        if (wanted && device != null && useFront == front) return;
        if (device != null) close();
        wanted = true;
        front = useFront;
        if (view.isAvailable()) openCamera();
    }

    void close() {
        wanted = false;
        opening = false;
        closeSession();
        releaseRecorder(true);
        if (device != null) { device.close(); device = null; }
    }

    /** Atualiza a pré-visualização quando a tela gira. */
    void setDisplayRotation(int rotation) {
        displayRotation = rotation;
        configureTransform();
    }

    private void openCamera() {
        if (opening || device != null) return;
        try {
            cameraId = null;
            String fallback = null;
            for (String id : manager.getCameraIdList()) {
                Integer facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
                if (fallback == null) fallback = id;
                if (facing != null && facing == (front ? CameraCharacteristics.LENS_FACING_FRONT
                        : CameraCharacteristics.LENS_FACING_BACK)) { cameraId = id; break; }
            }
            if (cameraId == null) cameraId = fallback;
            if (cameraId == null) { listener.onCameraError("Nenhuma câmera encontrada neste aparelho."); return; }
            CameraCharacteristics c = manager.getCameraCharacteristics(cameraId);
            Integer facing = c.get(CameraCharacteristics.LENS_FACING);
            front = facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT;
            Integer sensor = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
            sensorOrientation = sensor == null ? 90 : sensor;
            StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            previewSize = pick(map.getOutputSizes(SurfaceTexture.class), 1920, 1080);
            opening = true;
            manager.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) {
                    if (!wanted || !d.getId().equals(cameraId)) { d.close(); return; }
                    opening = false;
                    device = d;
                    startPreview();
                }
                @Override public void onDisconnected(CameraDevice d) {
                    opening = false;
                    d.close();
                    if (device == d) device = null;
                }
                @Override public void onError(CameraDevice d, int error) {
                    opening = false;
                    d.close();
                    if (device == d) device = null;
                    if (wanted) listener.onCameraError("A câmera está em uso por outro app ou não pôde ser aberta.");
                }
            }, handler);
        } catch (CameraAccessException | SecurityException | IllegalArgumentException e) {
            opening = false;
            listener.onCameraError("Não foi possível abrir a câmera.");
        }
    }

    /** Maior tamanho 16:9 que caiba no limite; sem 16:9, o maior que caiba. */
    private static Size pick(Size[] sizes, int maxW, int maxH) {
        Size best = null, any = null;
        for (Size s : sizes) {
            if (s.getWidth() > maxW || s.getHeight() > maxH) continue;
            boolean wide = s.getWidth() * 9 == s.getHeight() * 16;
            if (wide && (best == null || s.getWidth() > best.getWidth())) best = s;
            if (any == null || s.getWidth() * s.getHeight() > any.getWidth() * any.getHeight()) any = s;
        }
        if (best != null) return best;
        return any != null ? any : sizes[0];
    }

    private Surface previewSurface() {
        SurfaceTexture texture = view.getSurfaceTexture();
        if (texture == null) return null;
        texture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
        if (previewSurface == null) previewSurface = new Surface(texture);
        return previewSurface;
    }

    private void closeSession() {
        sessionGeneration++;
        if (session != null) {
            try { session.close(); } catch (RuntimeException ignored) { }
            session = null;
        }
    }

    private void startPreview() {
        if (device == null) return;
        Surface surface = previewSurface();
        if (surface == null) return;
        closeSession();
        configureTransform();
        startSession(Arrays.asList(surface), CameraDevice.TEMPLATE_PREVIEW, null);
    }

    private void startSession(final java.util.List<Surface> targets, final int template, final Runnable onReady) {
        try {
            final CameraDevice d = device;
            final int generation = sessionGeneration;
            d.createCaptureSession(targets, new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) {
                    if (device != d || generation != sessionGeneration) { s.close(); return; }
                    session = s;
                    try {
                        CaptureRequest.Builder b = d.createCaptureRequest(template);
                        for (Surface t : targets) b.addTarget(t);
                        b.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO);
                        s.setRepeatingRequest(b.build(), null, handler);
                        if (onReady != null) onReady.run();
                    } catch (CameraAccessException | IllegalStateException e) {
                        failed();
                    }
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) {
                    if (device == d && generation == sessionGeneration) failed();
                }
            }, handler);
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            failed();
        }
    }

    private void failed() {
        boolean wasRecording = recorder != null;
        releaseRecorder(true);
        listener.onCameraError(wasRecording ? "A câmera não conseguiu iniciar a gravação nesta qualidade."
                : "Não foi possível mostrar a câmera.");
        if (wasRecording && device != null) startPreview();
    }

    /** Recorte central da pré-visualização para preencher o TextureView, considerando a rotação da tela. */
    private void configureTransform() {
        if (previewSize == null) return;
        int vw = view.getWidth(), vh = view.getHeight();
        if (vw == 0 || vh == 0) return;
        float cx = vw / 2f, cy = vh / 2f;
        int pw = previewSize.getWidth(), ph = previewSize.getHeight();
        Matrix m = new Matrix();
        if (displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270) {
            RectF viewRect = new RectF(0, 0, vw, vh);
            RectF buffer = new RectF(0, 0, ph, pw);
            buffer.offset(cx - buffer.centerX(), cy - buffer.centerY());
            m.setRectToRect(viewRect, buffer, Matrix.ScaleToFit.FILL);
            float scale = Math.max((float) vh / ph, (float) vw / pw);
            m.postScale(scale, scale, cx, cy);
            m.postRotate(90 * (displayRotation - 2), cx, cy);
        } else {
            // Na orientação natural (retrato) a imagem em pé mede ph x pw e é esticada até vw x vh.
            float scale = Math.max((float) vw / ph, (float) vh / pw);
            m.setScale(ph * scale / vw, pw * scale / vh, cx, cy);
            if (displayRotation == Surface.ROTATION_180) m.postRotate(180, cx, cy);
        }
        view.setTransform(m);
    }

    /** Ângulo para o vídeo ficar em pé na orientação atual da tela. */
    private int orientationHint() {
        int degrees = displayRotation * 90;
        return front ? (sensorOrientation + degrees) % 360 : (sensorOrientation - degrees + 360) % 360;
    }

    /**
     * Prepara o gravador e a sessão de gravação. onReady roda quando tudo está pronto para
     * {@link #recorder()}.start(); em caso de erro o Listener é chamado.
     */
    void prepareRecording(File file, VideoQuality q, final Runnable onReady) {
        if (!isReady()) { listener.onCameraError("A câmera ainda não está pronta."); return; }
        Size videoSize;
        try {
            StreamConfigurationMap map = manager.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            videoSize = pick(map.getOutputSizes(MediaRecorder.class), q.width, q.height);
        } catch (CameraAccessException | RuntimeException e) {
            listener.onCameraError("Não foi possível consultar a câmera.");
            return;
        }
        MediaRecorder r = new MediaRecorder();
        recorder = r;
        recorderFile = file;
        try {
            r.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
            r.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setOutputFile(file.getAbsolutePath());
            r.setVideoEncodingBitRate(q.bitrate);
            r.setVideoFrameRate(30);
            r.setVideoSize(videoSize.getWidth(), videoSize.getHeight());
            r.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioEncodingBitRate(VideoQuality.AUDIO_BITRATE);
            r.setAudioSamplingRate(VideoQuality.AUDIO_RATE);
            r.setAudioChannels(1);
            r.setOrientationHint(orientationHint());
            r.prepare();
        } catch (IOException | RuntimeException e) {
            releaseRecorder(true);
            listener.onCameraError("Não foi possível preparar a gravação de vídeo nesta qualidade.");
            return;
        }
        Surface preview = previewSurface();
        closeSession();
        startSession(Arrays.asList(preview, r.getSurface()), CameraDevice.TEMPLATE_RECORD, onReady);
    }

    MediaRecorder recorder() { return recorder; }

    /** Desiste de uma gravação preparada e ainda não iniciada (ou que falhou ao iniciar). */
    void cancelRecording() {
        closeSession();
        releaseRecorder(true);
        startPreview();
    }

    /** Encerra a gravação; devolve false se o arquivo ficou inválido (e foi apagado). */
    boolean stopRecording() {
        if (recorder == null) return false;
        boolean ok = true;
        if (session != null) {
            try { session.stopRepeating(); } catch (CameraAccessException | RuntimeException ignored) { }
        }
        try { recorder.stop(); } catch (RuntimeException e) { ok = false; }
        closeSession();
        releaseRecorder(!ok);
        startPreview();
        return ok;
    }

    private void releaseRecorder(boolean deleteFile) {
        if (recorder == null) return;
        recorder.release();
        recorder = null;
        if (deleteFile && recorderFile != null) recorderFile.delete();
        recorderFile = null;
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
        previewSurface = null;
        if (!wanted) return;
        if (device == null) openCamera(); else startPreview();
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { configureTransform(); }

    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) {
        closeSession();
        if (previewSurface != null) { previewSurface.release(); previewSurface = null; }
        return true;
    }

    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { }
}
