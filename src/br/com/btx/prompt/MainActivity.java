package br.com.btx.prompt;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.ActivityNotFoundException;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.content.ClipData;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.TextureView;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_MIC = 1, REQ_EXPORT = 2, REQ_CAMERA = 3;
    private static final int IDLE = 0, COUNTDOWN = 1, RECORDING = 2, PAUSED = 3;
    private static final int ACCENT = 0xFFFFC107, RED = 0xFFE53935,
            SURFACE = 0xFF17171C, SURFACE_HIGH = 0xFF24242B, MUTED = 0xFF9A9AA5, BACKGROUND = 0xFF08080A;
    private static final String SAMPLE_TEXT = "Bem-vindo ao BTX Prompt Plus!\n\n"
            + "Toque em Scripts para criar e salvar os seus roteiros.\n\n"
            + "Escolha Áudio para gravar só a voz, ou Vídeo para se filmar com a câmera "
            + "enquanto lê este texto, que fica por cima da imagem.\n\n"
            + "Ajuste o tamanho da letra e a velocidade da rolagem. Depois toque no botão vermelho.\n\n"
            + "Após a contagem regressiva, o texto sobe sozinho enquanto você grava.\n\n"
            + "O texto aparece só na tela: ele não entra no vídeo gravado.\n\n"
            + "Você pode arrastar o texto com o dedo a qualquer momento.";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private ScriptStore store;
    private TextView scriptTitle;
    private int state = IDLE, quality = 2, videoQuality = 0, speed = 30, countdown;
    private boolean videoMode, recordingVideo;
    private TextureView cameraView;
    private VideoCamera camera;
    private TextView modeAudio, modeVideo;
    private LinearLayout segments;
    private MediaRecorder mediaRecorder;
    private WavRecorder wavRecorder;
    private File currentFile, exportFile;
    private MediaPlayer player;
    private long accumulatedMs, resumedAt, lastTick;
    private float scrollRemainder;
    private boolean touching;

    private TextView script, qualityInfo, timer, status, countdownView, speedValue, sizeValue;
    private ScrollView scroll;
    private ProgressBar level;
    private LinearLayout qualityBox, speedRow;
    private SeekBar liveSpeedBar, liveSizeBar;
    private LinearLayout sizeRow;
    private FrameLayout recordButton;
    private View recordIcon;
    private TextView editAction, middleAction, topAction, filesAction;
    private Dialog settingsDialog;
    private TextView[] qualityButtons = new TextView[0];

    static File recordingsDir(Context c) {
        File dir = new File(c.getFilesDir(), "gravacoes");
        dir.mkdirs();
        return dir;
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("btx", MODE_PRIVATE);
        quality = Math.max(0, Math.min(Quality.ALL.length - 1, prefs.getInt("quality", 2)));
        speed = prefs.getInt("speed", 30);
        videoMode = prefs.getBoolean("video", false);
        videoQuality = Math.max(0, Math.min(VideoQuality.ALL.length - 1, prefs.getInt("vquality", 0)));
        String path = saved == null ? null : saved.getString("export");
        if (path != null) exportFile = new File(path);
        store = new ScriptStore(prefs, SAMPLE_TEXT);
        buildUi();
        showCurrentScript();
        setMode(videoMode);
        updateControls();
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private int displayRotation() { return getWindowManager().getDefaultDisplay().getRotation(); }

    @Override protected void onStart() {
        super.onStart();
        openCameraIfNeeded();
    }

    private void openCameraIfNeeded() {
        if (videoMode && granted(Manifest.permission.CAMERA)) {
            camera.open(!prefs.getBoolean("backCamera", false), displayRotation());
        }
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        camera.setDisplayRotation(displayRotation());
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (exportFile != null) out.putString("export", exportFile.getPath());
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView label(String text, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private GradientDrawable shape(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Drawable touchable(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, shape(Color.WHITE, 14));
    }

    /** Item da barra inferior: ícone em cima e nome embaixo. */
    private TextView action(int icon, String text, View.OnClickListener click) {
        TextView t = label(text, 12, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setCompoundDrawablePadding(dp(4));
        t.setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0);
        t.setPadding(0, dp(10), 0, dp(8));
        t.setBackground(touchable(null));
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(click);
        return t;
    }

    private LinearLayout.LayoutParams margins(int width, int height, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, height);
        lp.topMargin = dp(top);
        return lp;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        root.setPadding(dp(12), dp(6), dp(12), dp(6));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), 0, 0, 0);
        TextView title = label("BTX Prompt Plus", 20, ACCENT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(shape(SURFACE, 20));
        pill.setPadding(dp(12), dp(5), dp(12), dp(5));
        status = label("", 11, MUTED);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        status.setPadding(0, 0, dp(8), 0);
        pill.addView(status);
        timer = label("00:00", 16, Color.WHITE);
        timer.setTypeface(Typeface.MONOSPACE);
        pill.addView(timer);
        header.addView(pill);
        root.addView(header, margins(-1, dp(44), 0));

        scriptTitle = label("", 13, MUTED);
        scriptTitle.setSingleLine(true);
        scriptTitle.setEllipsize(TextUtils.TruncateAt.END);
        scriptTitle.setPadding(dp(4), 0, dp(4), dp(6));
        root.addView(scriptTitle);

        FrameLayout stage = new FrameLayout(this);
        stage.setBackground(shape(SURFACE, 18));
        stage.setClipToOutline(true);
        cameraView = new TextureView(this);
        stage.addView(cameraView, new FrameLayout.LayoutParams(-1, -1));
        camera = new VideoCamera(this, cameraView, handler, new VideoCamera.Listener() {
            @Override public void onCameraError(String message) { cameraFailed(message); }
        });
        scroll = new ScrollView(this) {
            @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
                int action = e.getActionMasked();
                touching = action != android.view.MotionEvent.ACTION_UP
                        && action != android.view.MotionEvent.ACTION_CANCEL;
                return super.dispatchTouchEvent(e);
            }
            @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
                super.onSizeChanged(w, h, ow, oh);
                final int height = h;
                post(new Runnable() {
                    @Override public void run() {
                        script.setPadding(dp(20), dp(20), dp(20), height * 3 / 4);
                    }
                });
            }
        };
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(56));
        script = label("", prefs.getInt("size", 28), 0xFFF5F5F7);
        script.setLineSpacing(0, 1.2f);
        scroll.addView(script, new ViewGroup.LayoutParams(-1, -2));
        scroll.setScaleX(prefs.getBoolean("mirror", false) ? -1 : 1);
        stage.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        countdownView = label("", 110, ACCENT);
        countdownView.setGravity(Gravity.CENTER);
        countdownView.setBackgroundColor(0xDD000000);
        countdownView.setVisibility(View.GONE);
        stage.addView(countdownView, new FrameLayout.LayoutParams(-1, -1));
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        level = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        level.setMax(100);
        level.setProgressTintList(ColorStateList.valueOf(ACCENT));
        level.setProgressBackgroundTintList(ColorStateList.valueOf(SURFACE_HIGH));
        LinearLayout.LayoutParams levelParams = margins(-1, dp(8), 4);
        levelParams.leftMargin = levelParams.rightMargin = dp(18);
        root.addView(level, levelParams);

        // Seletor de qualidade (somente com o gravador parado).
        qualityBox = new LinearLayout(this);
        qualityBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout modes = new LinearLayout(this);
        modes.setBackground(shape(SURFACE, 16));
        modes.setPadding(dp(4), dp(4), dp(4), dp(4));
        modeAudio = segment("Áudio", new View.OnClickListener() {
            @Override public void onClick(View v) { setMode(false); }
        });
        modeVideo = segment("Vídeo", new View.OnClickListener() {
            @Override public void onClick(View v) { setMode(true); }
        });
        modes.addView(modeAudio, new LinearLayout.LayoutParams(0, dp(40), 1));
        modes.addView(modeVideo, new LinearLayout.LayoutParams(0, dp(40), 1));
        qualityBox.addView(modes);
        segments = new LinearLayout(this);
        segments.setBackground(shape(SURFACE, 16));
        segments.setPadding(dp(4), dp(4), dp(4), dp(4));
        qualityBox.addView(segments, margins(-1, -2, 6));
        qualityInfo = label("", 11, MUTED);
        qualityInfo.setGravity(Gravity.CENTER);
        qualityBox.addView(qualityInfo, margins(-1, -2, 4));
        root.addView(qualityBox, margins(-1, -2, 4));

        // Velocidade ao alcance durante a gravação.
        speedRow = new LinearLayout(this);
        speedRow.setOrientation(LinearLayout.VERTICAL);
        liveSpeedBar = seekBar("Velocidade da rolagem", 100, speed, new IntConsumer() {
            @Override public void accept(int v) { setSpeed(v); }
        });
        speedValue = label("", 12, MUTED);
        speedRow.addView(controlRow(speedValue, liveSpeedBar));
        // Tamanho da letra ao alcance no modo vídeo, para ajustar olhando a câmera.
        liveSizeBar = seekBar("Tamanho da letra", 46, prefs.getInt("size", 28) - 18, new IntConsumer() {
            @Override public void accept(int v) { setTextSize(v + 18); }
        });
        sizeValue = label("", 12, MUTED);
        sizeRow = controlRow(sizeValue, liveSizeBar);
        speedRow.addView(sizeRow);
        root.addView(speedRow, margins(-1, -2, 4));
        setTextSize(prefs.getInt("size", 28));
        setSpeed(speed);

        editAction = action(R.drawable.ic_edit, "Scripts", new View.OnClickListener() {
            @Override public void onClick(View v) { showLibrary(); }
        });
        middleAction = action(R.drawable.ic_tune, "Ajustes", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (state == IDLE) showSettings(); else togglePause();
            }
        });
        topAction = action(R.drawable.ic_top, "Início", new View.OnClickListener() {
            @Override public void onClick(View v) { scroll.scrollTo(0, 0); }
        });
        filesAction = action(R.drawable.ic_list, "Gravações", new View.OnClickListener() {
            @Override public void onClick(View v) { showRecordings(); }
        });

        recordButton = new FrameLayout(this);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(dp(3), Color.WHITE);
        recordButton.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), ring, null));
        recordIcon = new View(this);
        recordButton.addView(recordIcon);
        recordButton.setClickable(true);
        recordButton.setFocusable(true);
        recordButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (state == IDLE) requestStart();
                else if (state == COUNTDOWN) cancelCountdown();
                else stopRecording();
            }
        });

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(editAction, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(middleAction, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams recordParams = new LinearLayout.LayoutParams(dp(72), dp(72));
        recordParams.leftMargin = recordParams.rightMargin = dp(6);
        bar.addView(recordButton, recordParams);
        bar.addView(topAction, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(filesAction, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(bar, margins(-1, -2, 6));
        setContentView(root);
    }

    private interface IntConsumer { void accept(int value); }

    private SeekBar seekBar(String name, int max, int value, final IntConsumer onChange) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setProgress(value);
        bar.setContentDescription(name);
        bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(MUTED));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) onChange.accept(p); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        return bar;
    }

    /** Nome e valor à esquerda, barra à direita, em uma linha só. */
    private LinearLayout controlRow(TextView name, SeekBar bar) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        name.setSingleLine(true);
        row.addView(name, new LinearLayout.LayoutParams(dp(104), -2));
        row.addView(bar, new LinearLayout.LayoutParams(0, dp(36), 1));
        return row;
    }

    private void setTextSize(int sp) {
        script.setTextSize(sp);
        prefs.edit().putInt("size", sp).apply();
        sizeValue.setText("Letra: " + sp);
        liveSizeBar.setProgress(sp - 18);
    }

    private void setSpeed(int value) {
        speed = value;
        prefs.edit().putInt("speed", value).apply();
        speedValue.setText("Velocidade: " + value);
        liveSpeedBar.setProgress(value);
    }

    /** Painel de ajustes na parte de baixo, com o texto visível acima para conferir o resultado. */
    private void showSettings() {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = shape(SURFACE_HIGH, 0);
        float r = dp(22);
        background.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(background);
        sheet.setPadding(dp(20), dp(18), dp(20), dp(20));

        TextView heading = label("Ajustes", 18, Color.WHITE);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(heading);

        final TextView speedLabel = label("Velocidade: " + speed, 14, MUTED);
        sheet.addView(speedLabel, margins(-1, -2, 16));
        sheet.addView(seekBar("Velocidade", 100, speed, new IntConsumer() {
            @Override public void accept(int v) { setSpeed(v); speedLabel.setText("Velocidade: " + v); }
        }), margins(-1, dp(40), 0));

        int size = prefs.getInt("size", 28);
        final TextView sizeLabel = label("Tamanho da letra: " + size, 14, MUTED);
        sheet.addView(sizeLabel, margins(-1, -2, 10));
        sheet.addView(seekBar("Tamanho da letra", 46, size - 18, new IntConsumer() {
            @Override public void accept(int v) {
                setTextSize(v + 18);
                sizeLabel.setText("Tamanho da letra: " + (v + 18));
            }
        }), margins(-1, dp(40), 0));

        Switch mirror = new Switch(this);
        mirror.setText("Espelhar texto (vidro de teleprompter)");
        mirror.setTextColor(Color.WHITE);
        mirror.setTextSize(14);
        mirror.setChecked(prefs.getBoolean("mirror", false));
        mirror.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                scroll.setScaleX(on ? -1 : 1);
                prefs.edit().putBoolean("mirror", on).apply();
            }
        });
        sheet.addView(mirror, margins(-1, dp(48), 12));

        if (videoMode) {
            int dim = prefs.getInt("dim", 45);
            final TextView dimLabel = label("Escurecer a câmera atrás do texto: " + dim + "%", 14, MUTED);
            sheet.addView(dimLabel, margins(-1, -2, 10));
            sheet.addView(seekBar("Escurecer a câmera", 90, dim, new IntConsumer() {
                @Override public void accept(int v) {
                    prefs.edit().putInt("dim", v).apply();
                    dimLabel.setText("Escurecer a câmera atrás do texto: " + v + "%");
                    updateStage();
                }
            }), margins(-1, dp(40), 0));

            Switch back = new Switch(this);
            back.setText("Usar a câmera traseira");
            back.setTextColor(Color.WHITE);
            back.setTextSize(14);
            back.setChecked(prefs.getBoolean("backCamera", false));
            back.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                    prefs.edit().putBoolean("backCamera", on).apply();
                    openCameraIfNeeded();
                }
            });
            sheet.addView(back, margins(-1, dp(48), 4));
        }

        ScrollView container = new ScrollView(this);
        container.addView(sheet);
        settingsDialog = new Dialog(this);
        settingsDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        settingsDialog.setContentView(container);
        Window window = settingsDialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setDimAmount(0.15f);
        settingsDialog.show();
        window.setLayout(-1, -2);
    }

    private TextView segment(String text, View.OnClickListener click) {
        TextView t = label(text, 14, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(click);
        return t;
    }

    private void highlight(TextView t, boolean selected) {
        t.setBackground(touchable(selected ? shape(ACCENT, 12) : null));
        t.setTextColor(selected ? Color.BLACK : Color.WHITE);
        t.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setSelected(selected);
    }

    /** Alterna entre gravar só a voz e gravar vídeo com a câmera atrás do texto. */
    private void setMode(boolean video) {
        if (state != IDLE) return;
        if (video && !granted(Manifest.permission.CAMERA)) {
            requestPermissions(new String[] {Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, REQ_CAMERA);
            video = false;
        }
        videoMode = video;
        prefs.edit().putBoolean("video", video).apply();
        highlight(modeAudio, !video);
        highlight(modeVideo, video);
        segments.removeAllViews();
        int count = video ? VideoQuality.ALL.length : Quality.ALL.length;
        qualityButtons = new TextView[count];
        for (int i = 0; i < count; i++) {
            final int index = i;
            TextView t = segment(video ? VideoQuality.ALL[i].name : Quality.ALL[i].name, new View.OnClickListener() {
                @Override public void onClick(View v) { selectQuality(index); }
            });
            qualityButtons[i] = t;
            segments.addView(t, new LinearLayout.LayoutParams(0, dp(40), 1));
        }
        selectQuality(video ? videoQuality : quality);
        updateStage();
        updateControls();
        if (video) openCameraIfNeeded(); else camera.close();
    }

    /** No modo vídeo a câmera aparece no palco e o texto ganha um fundo escuro translúcido por cima. */
    private void updateStage() {
        cameraView.setVisibility(videoMode ? View.VISIBLE : View.GONE);
        int dim = prefs.getInt("dim", 45);
        scroll.setBackgroundColor(videoMode ? Color.argb(dim * 255 / 100, 0, 0, 0) : Color.TRANSPARENT);
        if (videoMode) script.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
        else script.setShadowLayer(0, 0, 0, 0);
        countdownView.setBackgroundColor(videoMode ? 0x88000000 : 0xDD000000);
    }

    private void cameraFailed(String message) {
        toast(message);
        if (state == COUNTDOWN && recordingVideo) {
            handler.removeCallbacks(countdownStep);
            countdownView.setVisibility(View.GONE);
            recordingVideo = false;
            state = IDLE;
            unlockOrientation();
            updateControls();
        }
    }

    private void unlockOrientation() { setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED); }

    private void selectQuality(int index) {
        if (videoMode) {
            videoQuality = index;
            prefs.edit().putInt("vquality", index).apply();
            qualityInfo.setText(VideoQuality.ALL[index].description());
        } else {
            quality = index;
            prefs.edit().putInt("quality", index).apply();
            qualityInfo.setText(Quality.ALL[index].description());
        }
        for (int i = 0; i < qualityButtons.length; i++) highlight(qualityButtons[i], i == index);
    }

    private void updateControls() {
        boolean idle = state == IDLE;
        boolean canPause = state == RECORDING || state == PAUSED;
        qualityBox.setVisibility(idle ? View.VISIBLE : View.GONE);
        // No modo vídeo, velocidade e tamanho da letra ficam sempre na tela.
        speedRow.setVisibility(idle && !videoMode ? View.GONE : View.VISIBLE);
        sizeRow.setVisibility(videoMode ? View.VISIBLE : View.GONE);
        level.setVisibility(idle ? View.INVISIBLE : View.VISIBLE);
        // INVISIBLE mantém o botão de gravar sempre no centro.
        editAction.setVisibility(idle ? View.VISIBLE : View.INVISIBLE);
        filesAction.setVisibility(idle ? View.VISIBLE : View.INVISIBLE);
        middleAction.setVisibility(idle || canPause ? View.VISIBLE : View.INVISIBLE);
        middleAction.setText(idle ? "Ajustes" : state == PAUSED ? "Continuar" : "Pausar");
        middleAction.setCompoundDrawablesWithIntrinsicBounds(0, idle ? R.drawable.ic_tune
                : state == PAUSED ? R.drawable.ic_play : R.drawable.ic_pause, 0, 0);

        GradientDrawable icon = shape(RED, idle ? 28 : 7);
        recordIcon.setBackground(icon);
        int iconSize = dp(idle ? 56 : 30);
        recordIcon.setLayoutParams(new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        recordButton.setContentDescription(idle ? "Gravar" : state == COUNTDOWN ? "Cancelar" : "Parar e salvar");

        status.setText(idle ? "PRONTO" : state == COUNTDOWN ? "PREPARE-SE"
                : state == PAUSED ? "PAUSADO" : "● GRAVANDO");
        status.setTextColor(idle ? MUTED : state == RECORDING ? RED : ACCENT);

        if (idle) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void requestStart() {
        boolean mic = granted(Manifest.permission.RECORD_AUDIO);
        boolean cam = !videoMode || granted(Manifest.permission.CAMERA);
        if (!mic || !cam) {
            requestPermissions(videoMode
                    ? new String[] {Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA}
                    : new String[] {Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        if (videoMode && !camera.isReady()) {
            openCameraIfNeeded();
            toast("A câmera ainda não está pronta. Tente de novo em instantes.");
            return;
        }
        stopPlayback();
        state = COUNTDOWN;
        countdown = 3;
        scroll.scrollTo(0, 0);
        countdownView.setText("");
        countdownView.setVisibility(View.VISIBLE);
        updateControls();
        if (!videoMode) {
            countdownStep.run();
            return;
        }
        // Prepara a câmera durante a contagem para o vídeo começar sem atraso.
        recordingVideo = true;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        VideoQuality q = VideoQuality.ALL[videoQuality];
        currentFile = new File(recordingsDir(this), "BTX_" + stamp() + "_video" + q.tag + ".mp4");
        camera.prepareRecording(currentFile, q, new Runnable() {
            @Override public void run() {
                if (state == COUNTDOWN && recordingVideo) countdownStep.run(); else camera.cancelRecording();
            }
        });
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date());
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] results) {
        if (code != REQ_MIC && code != REQ_CAMERA) return;
        boolean all = results.length > 0;
        for (int r : results) all &= r == PackageManager.PERMISSION_GRANTED;
        if (all) {
            if (code == REQ_CAMERA) setMode(true); else requestStart();
        } else {
            toast(code == REQ_CAMERA || videoMode
                    ? "Para gravar vídeo, libere a câmera e o microfone em Configurações > Apps > BTX Prompt Plus > Permissões."
                    : "Sem acesso ao microfone. Libere em Configurações > Apps > BTX Prompt Plus > Permissões.");
        }
    }

    private final Runnable countdownStep = new Runnable() {
        @Override public void run() {
            if (state != COUNTDOWN) return;
            if (countdown == 0) {
                countdownView.setVisibility(View.GONE);
                startRecording();
            } else {
                countdownView.setText(String.valueOf(countdown--));
                handler.postDelayed(this, 1000);
            }
        }
    };

    private void cancelCountdown() {
        handler.removeCallbacks(countdownStep);
        countdownView.setVisibility(View.GONE);
        state = IDLE;
        if (recordingVideo) {
            recordingVideo = false;
            camera.cancelRecording();
            unlockOrientation();
        }
        updateControls();
    }

    private void startRecording() {
        Quality q = Quality.ALL[quality];
        if (!recordingVideo) {
            currentFile = new File(recordingsDir(this), "BTX_" + stamp() + "_" + q.tag + q.extension());
        }
        try {
            if (recordingVideo) {
                mediaRecorder = camera.recorder();
                mediaRecorder.setOnErrorListener(new MediaRecorder.OnErrorListener() {
                    @Override public void onError(MediaRecorder mr, int what, int extra) { stopRecording(); }
                });
                mediaRecorder.start();
            } else if (q.isWav()) {
                WavRecorder w = new WavRecorder(currentFile, q.sampleRate);
                w.start();
                wavRecorder = w;
            } else {
                mediaRecorder = new MediaRecorder();
                mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                mediaRecorder.setAudioChannels(1);
                mediaRecorder.setAudioSamplingRate(q.sampleRate);
                mediaRecorder.setAudioEncodingBitRate(q.bitrate);
                mediaRecorder.setOutputFile(currentFile.getAbsolutePath());
                mediaRecorder.setOnErrorListener(new MediaRecorder.OnErrorListener() {
                    @Override public void onError(MediaRecorder mr, int what, int extra) { stopRecording(); }
                });
                mediaRecorder.prepare();
                mediaRecorder.start();
            }
        } catch (IOException | RuntimeException e) {
            if (recordingVideo) {
                mediaRecorder = null;
                recordingVideo = false;
                camera.cancelRecording();
                unlockOrientation();
            } else if (mediaRecorder != null) {
                mediaRecorder.release();
                mediaRecorder = null;
            }
            currentFile.delete();
            state = IDLE;
            updateControls();
            toast("Não foi possível gravar nesta qualidade. Verifique se outro app está usando o microfone ou a câmera.");
            return;
        }
        state = RECORDING;
        accumulatedMs = 0;
        resumedAt = lastTick = SystemClock.elapsedRealtime();
        scrollRemainder = 0;
        updateControls();
        handler.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (state != RECORDING && state != PAUSED) return;
            if (wavRecorder != null && wavRecorder.hasFailed()) {
                toast("A gravação foi interrompida.");
                stopRecording();
                return;
            }
            long now = SystemClock.elapsedRealtime();
            if (state == RECORDING) {
                long seconds = (accumulatedMs + now - resumedAt) / 1000;
                timer.setText(String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60));
                int peak = wavRecorder != null ? wavRecorder.takePeak() : mediaRecorder.getMaxAmplitude();
                double db = 20 * Math.log10(Math.max(1, peak) / 32767.0);
                level.setProgress((int) Math.max(0, Math.min(100, (db + 60) * 100 / 60)));
                if (!touching) {
                    // velocidade 0..100 corresponde a 0..100 dp por segundo
                    scrollRemainder += speed * getResources().getDisplayMetrics().density * (now - lastTick) / 1000f;
                    int pixels = (int) scrollRemainder;
                    scrollRemainder -= pixels;
                    if (pixels > 0) scroll.scrollBy(0, pixels);
                }
            }
            lastTick = now;
            handler.postDelayed(this, 33);
        }
    };

    /** pause/resume existem desde a API 24 (mínimo do app), mas não no android.jar 23 usado no build. */
    private void callRecorder(String method) {
        try {
            MediaRecorder.class.getMethod(method).invoke(mediaRecorder);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void togglePause() {
        long now = SystemClock.elapsedRealtime();
        try {
            if (state == RECORDING) {
                if (wavRecorder != null) wavRecorder.setPaused(true); else callRecorder("pause");
                accumulatedMs += now - resumedAt;
                state = PAUSED;
                level.setProgress(0);
            } else if (state == PAUSED) {
                if (wavRecorder != null) wavRecorder.setPaused(false); else callRecorder("resume");
                resumedAt = now;
                state = RECORDING;
            }
        } catch (RuntimeException e) {
            toast("Não foi possível pausar.");
        }
        updateControls();
    }

    private void stopRecording() {
        if (state != RECORDING && state != PAUSED) return;
        handler.removeCallbacks(tick);
        boolean ok = true;
        if (recordingVideo) {
            ok = camera.stopRecording();
            mediaRecorder = null;
            recordingVideo = false;
            unlockOrientation();
        } else if (wavRecorder != null) {
            ok = wavRecorder.stop();
            wavRecorder = null;
        } else if (mediaRecorder != null) {
            try { mediaRecorder.stop(); } catch (RuntimeException e) { ok = false; }
            mediaRecorder.release();
            mediaRecorder = null;
        }
        state = IDLE;
        level.setProgress(0);
        updateControls();
        if (!ok) currentFile.delete();
        toast(ok ? "Gravação salva. Veja em Gravações." : "Gravação muito curta ou com erro; não foi salva.");
    }

    /** Ao sair da tela o Android corta o microfone e a câmera, então a gravação é encerrada e salva. */
    @Override protected void onStop() {
        if (state == COUNTDOWN) cancelCountdown();
        else stopRecording();
        stopPlayback();
        camera.close();
        super.onStop();
    }

    private void showCurrentScript() {
        Script current = store.current();
        scriptTitle.setText(current == null ? "Nenhum script selecionado" : current.title);
        script.setText(current == null ? "Toque em Scripts para escolher ou criar um texto." : current.text);
        scroll.scrollTo(0, 0);
    }

    private Dialog fullScreen(View content) {
        Dialog dialog = new Dialog(this, R.style.AppTheme);
        dialog.setContentView(content);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }

    private LinearLayout page() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BACKGROUND);
        page.setPadding(dp(14), dp(8), dp(14), dp(10));
        return page;
    }

    private TextView pillButton(String text, boolean primary, View.OnClickListener click) {
        TextView t = label(text, 14, primary ? Color.BLACK : Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(16), 0, dp(16), 0);
        t.setBackground(touchable(shape(primary ? ACCENT : SURFACE_HIGH, 14)));
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(click);
        return t;
    }

    private LinearLayout topBar(String title, View left, View right) {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(left, new LinearLayout.LayoutParams(-2, dp(42)));
        TextView t = label(title, 18, Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(right, new LinearLayout.LayoutParams(-2, dp(42)));
        return bar;
    }

    private void showLibrary() {
        LinearLayout page = page();
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        final Dialog library = fullScreen(page);
        page.addView(topBar("Meus scripts",
                pillButton("Voltar", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { library.dismiss(); }
                }),
                pillButton("+ Novo", true, new View.OnClickListener() {
                    @Override public void onClick(View v) { editScript(null, library, list); }
                })));
        ScrollView listScroll = new ScrollView(this);
        listScroll.addView(list);
        page.addView(listScroll, margins(-1, -1, 10));
        fillLibrary(library, list);
        library.show();
    }

    private void fillLibrary(final Dialog library, final LinearLayout list) {
        list.removeAllViews();
        if (store.scripts.isEmpty()) {
            TextView empty = label("Nenhum script salvo.\nToque em + Novo para criar o primeiro.", 15, MUTED);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, margins(-1, -2, 48));
        }
        Script current = store.current();
        for (final Script item : store.scripts) {
            boolean inUse = item == current;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable background = shape(SURFACE, 16);
            if (inUse) background.setStroke(dp(2), ACCENT);
            card.setBackground(touchable(background));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { use(item, library); }
            });
            if (inUse) card.addView(label("EM USO", 11, ACCENT));
            TextView name = label(item.title, 17, Color.WHITE);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(name);
            TextView preview = label(item.preview(), 14, 0xFFD0D0D8);
            preview.setMaxLines(4);
            preview.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(preview, margins(-1, -2, 4));
            String date = new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(new Date(item.updatedAt));
            card.addView(label(item.stats() + " · " + date, 11, MUTED), margins(-1, -2, 6));

            LinearLayout actions = new LinearLayout(this);
            actions.setGravity(Gravity.END);
            actions.addView(pillButton("Excluir", false, new View.OnClickListener() {
                @Override public void onClick(View v) { confirmDeleteScript(item, library, list); }
            }), new LinearLayout.LayoutParams(-2, dp(38)));
            LinearLayout.LayoutParams spaced = new LinearLayout.LayoutParams(-2, dp(38));
            spaced.leftMargin = dp(8);
            actions.addView(pillButton("Editar", false, new View.OnClickListener() {
                @Override public void onClick(View v) { editScript(item, library, list); }
            }), spaced);
            actions.addView(pillButton("Usar", true, new View.OnClickListener() {
                @Override public void onClick(View v) { use(item, library); }
            }), spaced);
            card.addView(actions, margins(-1, -2, 10));
            list.addView(card, margins(-1, -2, list.getChildCount() == 0 ? 0 : 10));
        }
    }

    private void use(Script item, Dialog library) {
        store.setCurrent(item);
        showCurrentScript();
        library.dismiss();
    }

    private void confirmDeleteScript(final Script item, final Dialog library, final LinearLayout list) {
        new AlertDialog.Builder(this).setTitle("Excluir script?")
                .setMessage("\"" + item.title + "\" será apagado.")
                .setPositiveButton("Excluir", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        boolean wasCurrent = item == store.current();
                        store.scripts.remove(item);
                        store.save();
                        if (wasCurrent) {
                            store.setCurrent(null);
                            showCurrentScript();
                        }
                        fillLibrary(library, list);
                    }
                })
                .setNegativeButton("Cancelar", null).show();
    }

    private EditText field(String hint, String value, int inputType) {
        EditText f = new EditText(this);
        f.setHint(hint);
        f.setHintTextColor(MUTED);
        f.setTextColor(Color.WHITE);
        f.setTextSize(16);
        f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | inputType);
        f.setText(value);
        f.setBackground(shape(SURFACE, 14));
        f.setPadding(dp(14), dp(10), dp(14), dp(10));
        return f;
    }

    /** item nulo cria um script novo. */
    private void editScript(final Script item, final Dialog library, final LinearLayout list) {
        final String oldTitle = item == null ? "" : item.title;
        final String oldText = item == null ? "" : item.text;
        final EditText title = field("Título", oldTitle, 0);
        final EditText body = field("Escreva ou cole o texto do script", oldText,
                InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        body.setGravity(Gravity.TOP);

        LinearLayout page = page();
        final Dialog editor = fullScreen(page);
        final Runnable cancel = new Runnable() {
            @Override public void run() {
                if (title.getText().toString().equals(oldTitle)
                        && body.getText().toString().equals(oldText)) {
                    editor.dismiss();
                    return;
                }
                new AlertDialog.Builder(MainActivity.this).setTitle("Descartar alterações?")
                        .setPositiveButton("Descartar", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) { editor.dismiss(); }
                        })
                        .setNegativeButton("Continuar editando", null).show();
            }
        };
        page.addView(topBar(item == null ? "Novo script" : "Editar script",
                pillButton("Cancelar", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { cancel.run(); }
                }),
                pillButton("Salvar", true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String text = body.getText().toString();
                        if (text.trim().isEmpty()) {
                            toast("Escreva o texto do script antes de salvar.");
                            return;
                        }
                        String name = Script.titleFor(title.getText().toString(), text);
                        Script saved = item;
                        if (saved == null) {
                            saved = store.create(name, text);
                        } else {
                            saved.title = name;
                            saved.text = text;
                            saved.updatedAt = System.currentTimeMillis();
                        }
                        store.save();
                        if (saved == store.current()) showCurrentScript();
                        fillLibrary(library, list);
                        editor.dismiss();
                        toast("Script salvo.");
                    }
                })));
        page.addView(title, margins(-1, -2, 12));
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, 0, 1);
        bodyParams.topMargin = dp(8);
        page.addView(body, bodyParams);
        editor.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override public boolean onKey(DialogInterface d, int key, KeyEvent event) {
                if (key != KeyEvent.KEYCODE_BACK) return false;
                if (event.getAction() == KeyEvent.ACTION_UP) cancel.run();
                return true;
            }
        });
        editor.show();
    }

    private void showRecordings() {
        final File[] files = recordingsDir(this).listFiles();
        if (files == null || files.length == 0) { toast("Nenhuma gravação ainda."); return; }
        Arrays.sort(files, new Comparator<File>() {
            @Override public int compare(File a, File b) { return b.getName().compareTo(a.getName()); }
        });
        String[] names = new String[files.length];
        for (int i = 0; i < files.length; i++) {
            names[i] = files[i].getName() + "\n"
                    + String.format(new Locale("pt", "BR"), "%.1f MB", files[i].length() / 1e6);
        }
        new AlertDialog.Builder(this).setTitle("Gravações (áudio e vídeo)")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) { showActions(files[i]); }
                })
                .setNegativeButton("Fechar", null).show();
    }

    private static boolean isVideo(File f) { return f.getName().endsWith(".mp4"); }

    private void showActions(final File file) {
        String[] actions = {isVideo(file) ? "Assistir" : "Ouvir", "Compartilhar",
                isVideo(file) ? "Salvar vídeo no celular" : "Salvar cópia no celular", "Excluir"};
        new AlertDialog.Builder(this).setTitle(file.getName())
                .setItems(actions, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        if (i == 0) play(file);
                        else if (i == 1) share(file);
                        else if (i == 2) export(file);
                        else confirmDelete(file);
                    }
                })
                .setNegativeButton("Voltar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { showRecordings(); }
                }).show();
    }

    private void play(File file) {
        stopPlayback();
        if (isVideo(file)) {
            Uri uri = AudioProvider.uriFor(file);
            Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime(file))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try { startActivity(view); }
            catch (ActivityNotFoundException e) { toast("Nenhum app para reproduzir vídeo. Use Compartilhar."); }
            return;
        }
        player = new MediaPlayer();
        try {
            player.setDataSource(file.getAbsolutePath());
            player.prepare();
            player.start();
        } catch (IOException | RuntimeException e) {
            stopPlayback();
            toast("Não foi possível reproduzir.");
            return;
        }
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Reproduzindo")
                .setMessage(file.getName()).setPositiveButton("Parar", null).create();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { stopPlayback(); }
        });
        player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer mp) { dialog.dismiss(); }
        });
        dialog.show();
    }

    private void stopPlayback() {
        if (player != null) { player.release(); player = null; }
    }

    private String mime(File f) { return AudioProvider.mimeFor(f.getName()); }

    private void share(File file) {
        Uri uri = AudioProvider.uriFor(file);
        Intent send = new Intent(Intent.ACTION_SEND).setType(mime(file))
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri(file.getName(), uri));
        startActivity(Intent.createChooser(send, "Compartilhar gravação"));
    }

    private void export(File file) {
        exportFile = file;
        Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mime(file)).putExtra(Intent.EXTRA_TITLE, file.getName());
        try { startActivityForResult(create, REQ_EXPORT); }
        catch (ActivityNotFoundException e) { toast("Use a opção Compartilhar neste aparelho."); }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != REQ_EXPORT || result != RESULT_OK || data == null || data.getData() == null
                || exportFile == null) return;
        final File source = exportFile;
        final Uri target = data.getData();
        new Thread(new Runnable() {
            @Override public void run() {
                String message = "Cópia salva.";
                try (InputStream in = new FileInputStream(source);
                     OutputStream out = getContentResolver().openOutputStream(target)) {
                    byte[] buffer = new byte[65536];
                    int n;
                    while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                } catch (IOException | RuntimeException e) {
                    message = "Falha ao salvar a cópia.";
                }
                final String result = message;
                handler.post(new Runnable() {
                    @Override public void run() { toast(result); }
                });
            }
        }).start();
    }

    private void confirmDelete(final File file) {
        new AlertDialog.Builder(this).setTitle("Excluir gravação?").setMessage(file.getName())
                .setPositiveButton("Excluir", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (!file.delete()) toast("Não foi possível excluir.");
                    }
                })
                .setNegativeButton("Cancelar", null).show();
    }
}
