package com.consen.autodash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.KeyEvent;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Renderizador principal de Consen Dashboard (Nissan Kicks e-POWER).
 * Modo oscuro permanente, saludo dinámico por horario, tarjeta izquierda Spotify
 * con visualizador rítmico en vivo, tarjeta central inferior de Google Maps GPS
 * y tarjeta derecha de clima en tiempo real.
 */
public class DashboardCanvasRenderer {

    private final Context context;
    private Bitmap bgNight;
    private Bitmap defaultArt;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF rectF = new RectF();

    // Áreas táctiles interactivas
    public final RectF hitSpotify = new RectF();
    public final RectF hitPrev = new RectF();
    public final RectF hitPlayPause = new RectF();
    public final RectF hitNext = new RectF();
    public final RectF hitProgressBar = new RectF();
    public final RectF hitHeart = new RectF();
    public final RectF hitShuffle = new RectF();
    public final RectF hitRepeat = new RectF();
    public final RectF hitMaps = new RectF();
    public final RectF hitMapsCenter = new RectF();
    public final RectF hitWeather = new RectF();
    public final RectF hitPhone = new RectF();

    public DashboardCanvasRenderer(Context ctx) {
        this.context = ctx;
        loadBitmaps();
    }

    private void loadBitmaps() {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try {
            bgNight = BitmapFactory.decodeResource(context.getResources(), R.drawable.bg_night, opts);
        } catch (Throwable ignored) {}
        try {
            defaultArt = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_app);
        } catch (Throwable ignored) {}
    }

    public void render(Canvas canvas, int w, int h, boolean fullLayout) {
        if (w <= 0 || h <= 0) return;

        paint.setAntiAlias(true);
        paint.setFilterBitmap(true);
        paint.setDither(true);
        textPaint.setAntiAlias(true);
        textPaint.setSubpixelText(true);
        wavePaint.setAntiAlias(true);

        boolean night = true; // Modo oscuro permanente según solicitud del usuario

        // 1. Fondo nocturno Nissan Kicks elevado sobre la zona de tarjetas inferiores
        drawStudioBackground(canvas, w, h);

        // 2. Saludo dinámico ("Buenos días / tardes / noches, Nancy") + Fecha + Reloj compacto
        drawHeaderGreetingAndClock(canvas, w, h);

        // 3. Velocímetro transparente cerca de la camioneta
        drawSpeedometerNearCar(canvas, w, h);

        // 4. Tarjeta izquierda grande: Nuevo Reproductor Spotify con onda rítmica neón
        drawSpotifyHeroCard(canvas, w, h);

        // 5. Tarjeta inferior central: Google Maps en tiempo real con GPS y ubicación
        drawGoogleMapsCompactCard(canvas, w, h, night);

        // 6. Tarjeta inferior derecha: Clima en tiempo real
        drawWeatherCard(canvas, w, h, night);
    }

    private void drawStudioBackground(Canvas canvas, int w, int h) {
        LinearGradient baseGrad = new LinearGradient(
                0, 0, 0, h,
                new int[]{0xFF0A121F, 0xFF0F1827, 0xFF060A15},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(baseGrad);
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        if (bgNight != null && !bgNight.isRecycled()) {
            float imgW = bgNight.getWidth();
            float imgH = bgNight.getHeight();
            float screenAspect = (float) w / (float) h;
            float imgAspect = imgW / imgH;

            float dw, dh, dx, dy;
            float liftY = -h * 0.085f;
            if (screenAspect > imgAspect + 0.05f) {
                float scale = (float) h / imgH;
                dw = imgW * scale;
                dh = h;
                dx = w - dw;
                dy = liftY;
            } else {
                float scale = Math.max((float) w / imgW, (float) h / imgH);
                dw = imgW * scale;
                dh = imgH * scale;
                dx = (w - dw) * 0.65f;
                dy = (h - dh) * 0.50f + liftY;
            }

            rectF.set(dx, dy, dx + dw, dy + dh);
            paint.setAlpha(255);
            canvas.drawBitmap(bgNight, null, rectF, paint);

            float drawnBottom = dy + dh;
            if (drawnBottom < h) {
                Rect srcBot = new Rect(0, bgNight.getHeight() - 8, bgNight.getWidth(), bgNight.getHeight());
                RectF dstBot = new RectF(dx, drawnBottom - 2f, dx + dw, h);
                canvas.drawBitmap(bgNight, srcBot, dstBot, paint);
            }

            if (dx > 1f) {
                Rect srcLeft = new Rect(0, 0, 6, bgNight.getHeight());
                RectF dstLeft = new RectF(0, dy, dx + 2f, dy + dh);
                canvas.drawBitmap(bgNight, srcLeft, dstLeft, paint);
                if (drawnBottom < h) {
                    Rect srcCorner = new Rect(0, bgNight.getHeight() - 8, 6, bgNight.getHeight());
                    RectF dstCorner = new RectF(0, drawnBottom - 2f, dx + 2f, h);
                    canvas.drawBitmap(bgNight, srcCorner, dstCorner, paint);
                }
            }
        }
    }

    private void drawHeaderGreetingAndClock(Canvas canvas, int w, int h) {
        Date now = new Date();
        Locale esLocale = new Locale("es", "MX");

        String greeting = DashboardState.getDynamicGreeting();
        String dateStr = new SimpleDateFormat("EEEE, d 'de' MMMM", esLocale).format(now);
        if (!dateStr.isEmpty()) {
            dateStr = Character.toUpperCase(dateStr.charAt(0)) + dateStr.substring(1);
        }
        String timeStr = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(now).toLowerCase(Locale.getDefault());

        float leftX = w * 0.030f;
        float greetY = h * 0.112f;
        float dateY = h * 0.172f;

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(h * 0.068f);
        textPaint.setColor(0xFFF8FAFC);
        textPaint.setShadowLayer(8f, 0f, 2f, 0x88000000);
        canvas.drawText(greeting, leftX, greetY, textPaint);

        textPaint.clearShadowLayer();
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        textPaint.setTextSize(h * 0.036f);
        textPaint.setColor(0xFFCBD5E1);
        canvas.drawText(dateStr, leftX, dateY, textPaint);

        // Reloj compacto en la esquina superior derecha
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(h * 0.042f);
        textPaint.setColor(0xFFF8FAFC);
        canvas.drawText(timeStr, w * 0.968f, h * 0.078f, textPaint);

        hitPhone.set(w * 0.82f, 0, w, h * 0.12f);
    }

    private void drawSpeedometerNearCar(Canvas canvas, int w, int h) {
        // Velocímetro transparente integrado junto al frente de la camioneta
        float cx = w * 0.435f;
        float numY = h * 0.315f;

        textPaint.setShadowLayer(10f, 0f, 2f, 0xAA000000);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(h * 0.115f);
        textPaint.setColor(0xFFF8FAFC);
        canvas.drawText(String.valueOf(DashboardState.speedKmh), cx, numY, textPaint);

        float unitX = cx + w * 0.036f;
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(h * 0.030f);
        textPaint.setColor(0xFFCBD5E1);
        canvas.drawText("km/h", unitX, numY - h * 0.030f, textPaint);

        textPaint.clearShadowLayer();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(DashboardState.gpsActive ? 0xFF22C55E : 0xFFF59E0B);
        float dotR = Math.max(4f, h * 0.0065f);
        canvas.drawCircle(unitX + dotR, numY - h * 0.004f, dotR, paint);

        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(h * 0.021f);
        textPaint.setColor(0xFFCBD5E1);
        canvas.drawText("GPS", unitX + dotR * 3.0f, numY + h * 0.002f, textPaint);
    }

    /**
     * Nueva Tarjeta Principal Izquierda de Spotify inspirada en el diseño neón oscuro
     * con onda de audio reactiva al ritmo real de la música.
     */
    private void drawSpotifyHeroCard(Canvas canvas, int w, int h) {
        float cardL = w * 0.025f;
        float cardT = h * 0.220f;
        float cardW = w * 0.348f;
        float cardH = h * 0.710f;
        float cardR = cardW * 0.068f;

        RectF cardRect = new RectF(cardL, cardT, cardL + cardW, cardT + cardH);

        // Sombra exterior profunda
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x77000000);
        canvas.drawRoundRect(
                new RectF(cardL - 4f, cardT + 6f, cardL + cardW + 4f, cardT + cardH + 14f),
                cardR + 2f, cardR + 2f, paint);

        // Fondo interno recortado con gradientes luminosos fieles a la propuesta
        canvas.save();
        clipPath.reset();
        clipPath.addRoundRect(cardRect, cardR, cardR, Path.Direction.CW);
        canvas.clipPath(clipPath);

        // Base oscura profunda
        paint.setColor(0xFF0A0714);
        canvas.drawRect(cardRect, paint);

        // Glow naranja cálido inferior izquierdo
        RadialGradient orangeGlow = new RadialGradient(
                cardL + cardW * 0.15f, cardT + cardH * 0.88f, cardW * 0.65f,
                new int[]{0x66EA580C, 0x22EA580C, 0x00000000}, null, Shader.TileMode.CLAMP);
        paint.setShader(orangeGlow);
        canvas.drawRect(cardRect, paint);

        // Glow fucsia/magenta centro-derecha
        RadialGradient pinkGlow = new RadialGradient(
                cardL + cardW * 0.65f, cardT + cardH * 0.62f, cardW * 0.60f,
                new int[]{0x55EC4899, 0x22DB2777, 0x00000000}, null, Shader.TileMode.CLAMP);
        paint.setShader(pinkGlow);
        canvas.drawRect(cardRect, paint);

        // Glow morado esquina derecha
        RadialGradient purpleGlow = new RadialGradient(
                cardL + cardW * 0.92f, cardT + cardH * 0.35f, cardW * 0.58f,
                new int[]{0x557C3AED, 0x224F46E5, 0x00000000}, null, Shader.TileMode.CLAMP);
        paint.setShader(purpleGlow);
        canvas.drawRect(cardRect, paint);
        paint.setShader(null);

        // Cintas fluidas decorativas suaves en el fondo (como la referencia)
        Path ribbon = new Path();
        ribbon.moveTo(cardL, cardT + cardH * 0.45f);
        ribbon.cubicTo(
                cardL + cardW * 0.35f, cardT + cardH * 0.72f,
                cardL + cardW * 0.65f, cardT + cardH * 0.28f,
                cardL + cardW, cardT + cardH * 0.48f);
        ribbon.lineTo(cardL + cardW, cardT + cardH * 0.70f);
        ribbon.cubicTo(
                cardL + cardW * 0.65f, cardT + cardH * 0.48f,
                cardL + cardW * 0.32f, cardT + cardH * 0.85f,
                cardL, cardT + cardH * 0.60f);
        ribbon.close();
        LinearGradient ribbonGrad = new LinearGradient(
                cardL, cardT + cardH * 0.5f, cardL + cardW, cardT + cardH * 0.5f,
                new int[]{0x33F97316, 0x44EC4899, 0x338B5CF6}, null, Shader.TileMode.CLAMP);
        paint.setShader(ribbonGrad);
        canvas.drawPath(ribbon, paint);
        paint.setShader(null);

        float pad = cardW * 0.056f;

        // 1. Fila Superior: Logo Verde Spotify + "Spotify" y Corazón a la derecha
        float spLogoR = cardH * 0.036f;
        float spLogoX = cardL + pad + spLogoR;
        float spLogoY = cardT + pad + spLogoR;
        drawSpotifyBadge(canvas, spLogoX, spLogoY, spLogoR);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(cardH * 0.052f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText("Spotify", spLogoX + spLogoR * 1.55f, spLogoY + spLogoR * 0.44f, textPaint);

        // Corazón arriba a la derecha
        float heartS = cardH * 0.034f;
        float heartX = cardL + cardW - pad - heartS * 1.2f;
        float heartY = spLogoY;
        drawHeartIcon(canvas, heartX, heartY, heartS, DashboardState.isLiked);
        hitHeart.set(heartX - heartS * 2.2f, heartY - heartS * 2.2f,
                heartX + heartS * 2.2f, heartY + heartS * 2.2f);

        // 2. Fila Media: Carátula a la izquierda + Título/Artista/Álbum y Espectro a la derecha
        float artSize = Math.min(cardW * 0.37f, cardH * 0.39f);
        float artL = cardL + pad;
        float artT = spLogoY + spLogoR + cardH * 0.048f;
        RectF artRect = new RectF(artL, artT, artL + artSize, artT + artSize);

        Bitmap artBmp = (DashboardState.albumArt != null) ? DashboardState.albumArt : defaultArt;
        if (artBmp != null && !artBmp.isRecycled()) {
            canvas.save();
            Path artClip = new Path();
            artClip.addRoundRect(artRect, artSize * 0.11f, artSize * 0.11f, Path.Direction.CW);
            canvas.clipPath(artClip);
            paint.setAlpha(255);
            canvas.drawBitmap(artBmp, null, artRect, paint);
            canvas.restore();

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            paint.setColor(0x44FB923C);
            canvas.drawRoundRect(artRect, artSize * 0.11f, artSize * 0.11f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        hitSpotify.set(artRect);

        // Info de la canción a la derecha de la carátula
        float infoX = artRect.right + cardW * 0.045f;
        float infoMaxW = (cardL + cardW - pad) - infoX;

        String track = (DashboardState.trackTitle != null && !DashboardState.trackTitle.isEmpty())
                ? DashboardState.trackTitle : "Spotify";
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(cardH * 0.062f);
        textPaint.setColor(0xFFFFFFFF);
        float titleY = artT + cardH * 0.065f;
        canvas.drawText(ellipsizeText(track, textPaint, infoMaxW), infoX, titleY, textPaint);

        String artist = (DashboardState.trackArtist != null && !DashboardState.trackArtist.isEmpty())
                ? DashboardState.trackArtist : "Reproduce tu música";
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        textPaint.setTextSize(cardH * 0.042f);
        textPaint.setColor(0xFFE2E8F0);
        float artistY = titleY + cardH * 0.060f;
        canvas.drawText(ellipsizeText(artist, textPaint, infoMaxW), infoX, artistY, textPaint);

        if (DashboardState.trackAlbum != null && !DashboardState.trackAlbum.isEmpty()) {
            float discR = cardH * 0.014f;
            float albumY = artistY + cardH * 0.046f;
            drawAlbumDiscIcon(canvas, infoX + discR, albumY - discR * 0.72f, discR, 0xFFC4B5FD);
            textPaint.setTextSize(cardH * 0.031f);
            textPaint.setColor(0xFFC4B5FD);
            canvas.drawText(ellipsizeText(DashboardState.trackAlbum, textPaint, infoMaxW - discR * 2.8f),
                    infoX + discR * 2.8f, albumY, textPaint);
        }

        // 3. Visualizador Espectral + Onda Sinusoidal Brillante al ritmo de la música
        float[] bands = AudioBeatTracker.updateAndGetBands(context, DashboardState.isPlaying);
        float bassEnergy = AudioBeatTracker.getBassEnergy();

        // Zona de barras espectrales (a la derecha de la carátula, apoyadas sobre la onda)
        float waveLineY = artRect.bottom + cardH * 0.015f;
        float barsBaseY = artRect.bottom - cardH * 0.015f;
        float barsMaxH = Math.max(24f, artRect.bottom - (artistY + cardH * 0.070f));
        drawNeonVisualizerBars(canvas, infoX, barsBaseY, infoMaxW, barsMaxH, bands);

        // Onda sinusoidal luminosa que recorre todo el ancho de la tarjeta (idéntica a la propuesta)
        drawNeonFlowingWave(canvas, cardL, cardL + cardW, waveLineY, cardH * 0.042f, bassEnergy, DashboardState.isPlaying);

        // 4. Barra de progreso blanca + Tiempos
        float barLeft = cardL + pad;
        float barRight = cardL + cardW - pad;
        float barY = waveLineY + cardH * 0.088f;
        float barW = barRight - barLeft;

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(4f, cardH * 0.0085f));
        paint.setColor(0x45FFFFFF);
        canvas.drawLine(barLeft, barY, barRight, barY, paint);

        float progress = DashboardState.getSongProgress();
        float knobX = barLeft + barW * progress;
        if (progress > 0.002f) {
            paint.setColor(0xFFFFFFFF);
            canvas.drawLine(barLeft, barY, knobX, barY, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(knobX, barY, Math.max(6f, cardH * 0.013f), paint);

        hitProgressBar.set(barLeft, barY - cardH * 0.055f, barRight, barY + cardH * 0.055f);

        long currentPos = DashboardState.getCurrentPositionMs();
        long totalDur = DashboardState.trackDurationMs;
        String curStr = DashboardState.formatTime(currentPos);
        String durStr = (totalDur > 0) ? DashboardState.formatTime(totalDur) : "--:--";

        float timeY = barY + cardH * 0.048f;
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        textPaint.setTextSize(cardH * 0.032f);
        textPaint.setColor(0xFFE2E8F0);
        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(curStr, barLeft, timeY, textPaint);

        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(durStr, barRight, timeY, textPaint);

        // 5. Fila Inferior de 5 Controles (Shuffle, Prev, Play/Pause neón, Next, Repeat)
        float ctrlY = (timeY + cardRect.bottom - pad * 0.5f) * 0.50f;
        float playR = cardH * 0.072f;
        float playX = cardRect.centerX();

        float shuffleX = cardL + cardW * 0.16f;
        float prevX = cardL + cardW * 0.32f;
        float nextX = cardL + cardW * 0.68f;
        float repeatX = cardL + cardW * 0.84f;

        drawShuffleIcon(canvas, shuffleX, ctrlY, playR * 0.44f, 0xFFE2E8F0);
        hitShuffle.set(shuffleX - playR, ctrlY - playR, shuffleX + playR, ctrlY + playR);

        drawPrevNextIcon(canvas, prevX, ctrlY, playR * 0.42f, true, 0xFFFFFFFF);
        hitPrev.set(prevX - playR, ctrlY - playR, prevX + playR, ctrlY + playR);

        // Círculo Play/Pause oscuro con aro exterior degradado naranja -> rosa -> morado
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF140C24);
        canvas.drawCircle(playX, ctrlY, playR, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(3.2f, playR * 0.095f));
        LinearGradient ringGrad = new LinearGradient(
                playX - playR, ctrlY - playR, playX + playR, ctrlY + playR,
                new int[]{0xFFFB923C, 0xFFEC4899, 0xFF8B5CF6}, null, Shader.TileMode.CLAMP);
        paint.setShader(ringGrad);
        canvas.drawCircle(playX, ctrlY, playR, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);

        drawPlayPauseGlyph(canvas, playX, ctrlY, playR * 0.42f, DashboardState.isPlaying);
        hitPlayPause.set(playX - playR * 1.15f, ctrlY - playR * 1.15f,
                playX + playR * 1.15f, ctrlY + playR * 1.15f);

        drawPrevNextIcon(canvas, nextX, ctrlY, playR * 0.42f, false, 0xFFFFFFFF);
        hitNext.set(nextX - playR, ctrlY - playR, nextX + playR, ctrlY + playR);

        drawRepeatIcon(canvas, repeatX, ctrlY, playR * 0.44f, 0xFFE2E8F0);
        hitRepeat.set(repeatX - playR, ctrlY - playR, repeatX + playR, ctrlY + playR);

        canvas.restore();

        // Contorno exterior luminoso neón de la tarjeta completa
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.6f);
        LinearGradient borderGrad = new LinearGradient(
                cardL, cardT + cardH, cardL + cardW, cardT,
                new int[]{0xFFFB923C, 0xFFEC4899, 0xFF8B5CF6, 0xFF6366F1}, null, Shader.TileMode.CLAMP);
        paint.setShader(borderGrad);
        canvas.drawRoundRect(cardRect, cardR, cardR, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawNeonVisualizerBars(Canvas canvas, float left, float baseY, float width, float maxH, float[] bands) {
        if (bands == null || bands.length == 0 || maxH <= 8f) return;
        int n = bands.length;
        float step = width / n;
        float barW = Math.max(3.5f, step * 0.56f);

        LinearGradient barGrad = new LinearGradient(
                left, baseY - maxH, left + width, baseY,
                new int[]{0xFFFB923C, 0xFFF43F5E, 0xFFD946EF, 0xFF8B5CF6}, null, Shader.TileMode.CLAMP);

        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setStrokeWidth(barW);
        wavePaint.setShader(barGrad);

        for (int i = 0; i < n; i++) {
            float barH = Math.max(barW * 1.2f, maxH * bands[i]);
            float x = left + i * step + step * 0.5f;
            canvas.drawLine(x, baseY, x, baseY - barH, wavePaint);
        }
        wavePaint.setShader(null);
        wavePaint.setStyle(Paint.Style.FILL);
    }

    private void drawNeonFlowingWave(Canvas canvas, float left, float right, float centerY, float ampMax, float bassEnergy, boolean isPlaying) {
        float phase = isPlaying ? (DashboardState.getCurrentPositionMs() / 1000f) * 3.8f : 0.8f;
        float amp = ampMax * (0.28f + 0.72f * bassEnergy);
        int steps = 48;
        float w = right - left;

        Path wavePath = new Path();
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            float x = left + t * w;
            float env = (float) Math.sin(t * Math.PI);
            float yOff = (float) (Math.sin(t * Math.PI * 3.5 + phase) * 0.65
                    + Math.cos(t * Math.PI * 5.2 - phase * 0.7) * 0.35);
            float y = centerY + yOff * amp * env;
            if (i == 0) wavePath.moveTo(x, y);
            else wavePath.lineTo(x, y);
        }

        LinearGradient waveGrad = new LinearGradient(
                left, centerY, right, centerY,
                new int[]{0xFFFB923C, 0xFFEC4899, 0xFFA855F7, 0xFF6366F1}, null, Shader.TileMode.CLAMP);

        // Resplandor difuso de la onda
        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setShader(waveGrad);
        wavePaint.setAlpha(95);
        wavePaint.setStrokeWidth(Math.max(9f, ampMax * 0.38f));
        canvas.drawPath(wavePath, wavePaint);

        // Trazo neón nítido central
        wavePaint.setAlpha(245);
        wavePaint.setStrokeWidth(Math.max(2.6f, ampMax * 0.11f));
        canvas.drawPath(wavePath, wavePaint);

        wavePaint.setAlpha(255);
        wavePaint.setShader(null);
        wavePaint.setStyle(Paint.Style.FILL);
    }

    /**
     * Tarjeta compacta de Google Maps ubicada en la zona inferior central (donde antes estaba Spotify).
     * Panel izquierdo con encabezado, ubicación real y botón Abrir mapa; panel derecho con mapa GPS en vivo.
     */
    private void drawGoogleMapsCompactCard(Canvas canvas, int w, int h, boolean night) {
        float cardL = w * 0.390f;
        float cardT = h * 0.655f;
        float cardW = w * 0.390f;
        float cardH = h * 0.275f;
        float cardR = cardH * 0.14f;

        RectF cardRect = new RectF(cardL, cardT, cardL + cardW, cardT + cardH);
        drawGlassCard(canvas, cardRect, cardR, night);

        float pad = cardH * 0.085f;
        float leftColW = cardW * 0.39f;

        // 1. Panel Izquierdo: Pin Google Maps + Título + Lugar en tiempo real + Botón Abrir mapa
        float pinR = cardH * 0.082f;
        float pinX = cardL + pad + pinR;
        float pinY = cardT + pad + pinR * 1.15f;
        drawGoogleMapsPin(canvas, pinX, pinY, pinR);

        float textLeft = pinX + pinR * 1.55f;
        float leftMaxW = (cardL + leftColW) - textLeft;

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(cardH * 0.112f);
        textPaint.setColor(0xFFF8FAFC);
        canvas.drawText(ellipsizeText("Google Maps", textPaint, leftMaxW), textLeft, pinY + pinR * 0.35f, textPaint);

        // Ubicación en tiempo real (en 1 o 2 líneas dentro del ancho izquierdo)
        String place = (DashboardState.currentPlaceName != null && !DashboardState.currentPlaceName.isEmpty())
                ? DashboardState.currentPlaceName : "Tu ubicación";
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        textPaint.setTextSize(cardH * 0.078f);
        textPaint.setColor(0xFFCBD5E1);
        float fullLeftTextW = leftColW - pad;
        drawTwoLineEllipsizedText(canvas, place, cardL + pad, pinY + cardH * 0.21f, cardH * 0.098f, fullLeftTextW, textPaint);

        // Botón Azul "Abrir mapa" abajo a la izquierda
        float btnL = cardL + pad;
        float btnW = leftColW - pad * 1.15f;
        float btnH = cardH * 0.235f;
        float btnT = cardT + cardH - pad - btnH;
        float btnR = btnH * 0.34f;
        RectF btnRect = new RectF(btnL, btnT, btnL + btnW, btnT + btnH);

        LinearGradient btnGrad = new LinearGradient(
                btnL, btnT, btnL + btnW, btnT + btnH,
                new int[]{0xFF2563EB, 0xFF1D4ED8}, null, Shader.TileMode.CLAMP);
        paint.setShader(btnGrad);
        canvas.drawRoundRect(btnRect, btnR, btnR, paint);
        paint.setShader(null);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(btnH * 0.40f);
        textPaint.setColor(Color.WHITE);
        canvas.drawText("Abrir mapa", btnRect.centerX() - btnH * 0.16f, btnRect.centerY() + btnH * 0.14f, textPaint);
        drawExternalLinkIcon(canvas, btnRect.right - btnH * 0.55f, btnRect.centerY(), btnH * 0.26f, Color.WHITE);

        // 2. Panel Derecho: Visor de Mapa GPS en Tiempo Real (altura completa interna)
        float mapL = cardL + leftColW + pad * 0.5f;
        float mapT = cardT + pad;
        float mapR = (cardL + cardW) - pad;
        float mapB = (cardT + cardH) - pad;
        float mapCorner = cardH * 0.10f;
        RectF mapRect = new RectF(mapL, mapT, mapR, mapB);

        canvas.save();
        clipPath.reset();
        clipPath.addRoundRect(mapRect, mapCorner, mapCorner, Path.Direction.CW);
        canvas.clipPath(clipPath);
        MapTileManager.drawLiveMap(
                canvas, mapRect,
                DashboardState.currentLat,
                DashboardState.currentLon,
                DashboardState.currentBearing,
                night
        );
        canvas.restore();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(0x4464748B);
        canvas.drawRoundRect(mapRect, mapCorner, mapCorner, paint);
        paint.setStyle(Paint.Style.FILL);

        // Botón circular flotante de centrar ubicación GPS dentro del mapa
        float gpsBtnR = cardH * 0.088f;
        float gpsBtnX = mapRect.right - gpsBtnR * 1.45f;
        float gpsBtnY = mapRect.bottom - gpsBtnR * 1.45f;

        paint.setColor(0x55000000);
        canvas.drawCircle(gpsBtnX, gpsBtnY + 2f, gpsBtnR + 1.5f, paint);
        paint.setColor(0xEE1E293B);
        canvas.drawCircle(gpsBtnX, gpsBtnY, gpsBtnR, paint);
        drawCrosshairIcon(canvas, gpsBtnX, gpsBtnY, gpsBtnR * 0.56f, 0xFFF8FAFC);

        hitMapsCenter.set(gpsBtnX - gpsBtnR * 1.5f, gpsBtnY - gpsBtnR * 1.5f,
                gpsBtnX + gpsBtnR * 1.5f, gpsBtnY + gpsBtnR * 1.5f);
        hitMaps.set(cardRect);
    }

    private void drawWeatherCard(Canvas canvas, int w, int h, boolean night) {
        float cardL = w * 0.796f;
        float cardT = h * 0.655f;
        float cardW = w * 0.180f;
        float cardH = h * 0.275f;
        float cardR = cardH * 0.14f;

        RectF cardRect = new RectF(cardL, cardT, cardL + cardW, cardT + cardH);
        drawGlassCard(canvas, cardRect, cardR, night);
        hitWeather.set(cardRect);

        float pad = cardW * 0.095f;
        float leftX = cardL + pad;

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(cardH * 0.094f);
        textPaint.setColor(0xFFCBD5E1);
        canvas.drawText("Clima", leftX, cardT + pad + cardH * 0.055f, textPaint);

        String tempStr = (DashboardState.weatherTemp != null && !DashboardState.weatherTemp.isEmpty())
                ? DashboardState.weatherTemp : "--°";
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(cardH * 0.275f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText(tempStr, leftX, cardT + cardH * 0.49f, textPaint);

        float iconCenterX = cardL + cardW - pad - cardW * 0.18f;
        float iconCenterY = cardT + cardH * 0.34f;
        drawWeatherVectorIcon(canvas, iconCenterX, iconCenterY, cardH * 0.21f,
                DashboardState.weatherCode, DashboardState.weatherIsDay);

        String desc = (DashboardState.weatherDesc != null && !DashboardState.weatherDesc.isEmpty())
                ? DashboardState.weatherDesc : "Parcialmente nublado";
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(cardH * 0.086f);
        textPaint.setColor(0xFFE2E8F0);
        canvas.drawText(ellipsizeText(desc, textPaint, cardW - pad * 2f), leftX, cardT + cardH * 0.72f, textPaint);

        String maxMin = "Máx. " + DashboardState.weatherMaxTemp + " • Mín. " + DashboardState.weatherMinTemp;
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        textPaint.setTextSize(cardH * 0.074f);
        textPaint.setColor(0xFF94A3B8);
        canvas.drawText(ellipsizeText(maxMin, textPaint, cardW - pad * 2f), leftX, cardT + cardH * 0.87f, textPaint);
    }

    // ==================== HELPERS DE ESTILO E ÍCONOS ====================

    private void drawGlassCard(Canvas canvas, RectF rect, float radius, boolean night) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(night ? 0x55000000 : 0x1A0F172A);
        canvas.drawRoundRect(
                new RectF(rect.left - 3f, rect.top + 5f, rect.right + 3f, rect.bottom + 12f),
                radius + 2f, radius + 2f, paint);

        paint.setColor(night ? 0xD9111827 : 0xE6FFFFFF);
        canvas.drawRoundRect(rect, radius, radius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setColor(night ? 0x4464748B : 0xAAFFFFFF);
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawTwoLineEllipsizedText(Canvas canvas, String text, float x, float startY, float lineStep, float maxW, Paint p) {
        if (text == null || text.isEmpty()) return;
        if (p.measureText(text) <= maxW) {
            canvas.drawText(text, x, startY, p);
            return;
        }
        String[] words = text.split("\\s+");
        StringBuilder line1 = new StringBuilder();
        int idx = 0;
        while (idx < words.length) {
            String candidate = line1.length() == 0 ? words[idx] : line1 + " " + words[idx];
            if (p.measureText(candidate) <= maxW) {
                line1 = new StringBuilder(candidate);
                idx++;
            } else {
                break;
            }
        }
        if (line1.length() == 0) {
            canvas.drawText(ellipsizeText(text, p, maxW), x, startY, p);
            return;
        }
        canvas.drawText(line1.toString(), x, startY, p);
        StringBuilder rem = new StringBuilder();
        for (int i = idx; i < words.length; i++) {
            if (rem.length() > 0) rem.append(" ");
            rem.append(words[i]);
        }
        if (rem.length() > 0) {
            canvas.drawText(ellipsizeText(rem.toString(), p, maxW), x, startY + lineStep, p);
        }
    }

    private String ellipsizeText(String text, Paint p, float maxW) {
        if (text == null) return "";
        if (p.measureText(text) <= maxW || maxW <= 10f) return text;
        String t = text;
        while (t.length() > 3 && p.measureText(t + "…") > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "…";
    }

    private void drawHeartIcon(Canvas canvas, float cx, float cy, float s, boolean liked) {
        Path heart = new Path();
        heart.moveTo(cx, cy + s * 0.85f);
        heart.cubicTo(cx - s * 1.35f, cy + s * 0.05f, cx - s * 1.15f, cy - s * 1.05f, cx, cy - s * 0.35f);
        heart.cubicTo(cx + s * 1.15f, cy - s * 1.05f, cx + s * 1.35f, cy + s * 0.05f, cx, cy + s * 0.85f);
        heart.close();

        if (liked) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFF43F5E);
            canvas.drawPath(heart, paint);
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.4f, s * 0.16f));
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(0xFFFFFFFF);
            canvas.drawPath(heart, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawShuffleIcon(Canvas canvas, float cx, float cy, float r, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(2.2f, r * 0.16f));
        paint.setColor(color);

        Path p1 = new Path();
        p1.moveTo(cx - r * 0.85f, cy - r * 0.45f);
        p1.lineTo(cx - r * 0.25f, cy - r * 0.45f);
        p1.lineTo(cx + r * 0.25f, cy + r * 0.45f);
        p1.lineTo(cx + r * 0.85f, cy + r * 0.45f);
        canvas.drawPath(p1, paint);

        Path p2 = new Path();
        p2.moveTo(cx - r * 0.85f, cy + r * 0.45f);
        p2.lineTo(cx - r * 0.25f, cy + r * 0.45f);
        p2.lineTo(cx + r * 0.25f, cy - r * 0.45f);
        p2.lineTo(cx + r * 0.85f, cy - r * 0.45f);
        canvas.drawPath(p2, paint);

        // Puntas de flecha
        canvas.drawLine(cx + r * 0.60f, cy - r * 0.70f, cx + r * 0.88f, cy - r * 0.45f, paint);
        canvas.drawLine(cx + r * 0.60f, cy - r * 0.20f, cx + r * 0.88f, cy - r * 0.45f, paint);
        canvas.drawLine(cx + r * 0.60f, cy + r * 0.20f, cx + r * 0.88f, cy + r * 0.45f, paint);
        canvas.drawLine(cx + r * 0.60f, cy + r * 0.70f, cx + r * 0.88f, cy + r * 0.45f, paint);

        paint.setStyle(Paint.Style.FILL);
    }

    private void drawRepeatIcon(Canvas canvas, float cx, float cy, float r, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(2.2f, r * 0.16f));
        paint.setColor(color);

        RectF arc = new RectF(cx - r * 0.82f, cy - r * 0.48f, cx + r * 0.82f, cy + r * 0.48f);
        canvas.drawRoundRect(arc, r * 0.35f, r * 0.35f, paint);

        // Pequeña flecha superior derecha
        canvas.drawLine(cx + r * 0.20f, cy - r * 0.72f, cx + r * 0.48f, cy - r * 0.48f, paint);
        canvas.drawLine(cx + r * 0.20f, cy - r * 0.24f, cx + r * 0.48f, cy - r * 0.48f, paint);

        paint.setStyle(Paint.Style.FILL);
    }

    private void drawGoogleMapsPin(Canvas canvas, float cx, float cy, float size) {
        float r = size * 0.65f;
        paint.setStyle(Paint.Style.FILL);

        Path pin = new Path();
        pin.addCircle(cx, cy - r * 0.25f, r, Path.Direction.CW);
        pin.moveTo(cx - r * 0.88f, cy + r * 0.12f);
        pin.lineTo(cx, cy + r * 1.45f);
        pin.lineTo(cx + r * 0.88f, cy + r * 0.12f);
        pin.close();

        paint.setColor(0xFF34A853);
        canvas.drawPath(pin, paint);

        RectF topArc = new RectF(cx - r, cy - r * 1.25f, cx + r, cy + r * 0.75f);
        paint.setColor(0xFFEA4335);
        canvas.drawArc(topArc, 210, 150, true, paint);
        paint.setColor(0xFF4285F4);
        canvas.drawArc(topArc, 0, 95, true, paint);
        paint.setColor(0xFFFBBC05);
        canvas.drawArc(topArc, 130, 85, true, paint);

        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy - r * 0.25f, r * 0.42f, paint);
    }

    private void drawCrosshairIcon(Canvas canvas, float cx, float cy, float r, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2.2f, r * 0.18f));
        paint.setColor(color);
        canvas.drawCircle(cx, cy, r * 0.62f, paint);
        canvas.drawLine(cx - r, cy, cx - r * 0.45f, cy, paint);
        canvas.drawLine(cx + r * 0.45f, cy, cx + r, cy, paint);
        canvas.drawLine(cx, cy - r, cx, cy - r * 0.45f, paint);
        canvas.drawLine(cx, cy + r * 0.45f, cx, cy + r, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, r * 0.22f, paint);
    }

    private void drawExternalLinkIcon(Canvas canvas, float cx, float cy, float r, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(2.4f, r * 0.22f));
        paint.setColor(color);

        Path box = new Path();
        box.moveTo(cx - r * 0.1f, cy - r * 0.85f);
        box.lineTo(cx - r * 0.85f, cy - r * 0.85f);
        box.lineTo(cx - r * 0.85f, cy + r * 0.85f);
        box.lineTo(cx + r * 0.85f, cy + r * 0.85f);
        box.lineTo(cx + r * 0.85f, cy + r * 0.1f);
        canvas.drawPath(box, paint);

        canvas.drawLine(cx - r * 0.15f, cy + r * 0.15f, cx + r * 0.85f, cy - r * 0.85f, paint);
        canvas.drawLine(cx + r * 0.25f, cy - r * 0.85f, cx + r * 0.85f, cy - r * 0.85f, paint);
        canvas.drawLine(cx + r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy - r * 0.25f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawSpotifyBadge(Canvas canvas, float cx, float cy, float r) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF1DB954);
        canvas.drawCircle(cx, cy, r, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0xFF0A0714);
        paint.setStrokeWidth(Math.max(1.8f, r * 0.16f));

        for (int i = 0; i < 3; i++) {
            float offset = (i - 1) * r * 0.34f;
            float arcW = r * (0.65f - i * 0.12f);
            RectF arcR = new RectF(cx - arcW, cy + offset - r * 0.15f, cx + arcW, cy + offset + r * 0.45f);
            canvas.drawArc(arcR, 215, 110, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawAlbumDiscIcon(Canvas canvas, float cx, float cy, float r, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, r * 0.28f));
        paint.setColor(color);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, r * 0.32f, paint);
    }

    private void drawWeatherVectorIcon(Canvas canvas, float cx, float cy, float size, int code, boolean isDay) {
        boolean hasRain = (code >= 51 && code <= 82) || code >= 95;
        boolean fullCloud = (code == 3 || code == 45 || code == 48 || hasRain);
        boolean partlyCloudy = (code == 1 || code == 2);

        if (isDay && !fullCloud) {
            float sunR = partlyCloudy ? size * 0.40f : size * 0.52f;
            float sx = partlyCloudy ? cx + size * 0.18f : cx;
            float sy = partlyCloudy ? cy - size * 0.18f : cy;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(2.5f, size * 0.08f));
            paint.setColor(0xFFF59E0B);
            for (int i = 0; i < 8; i++) {
                double ang = i * Math.PI / 4.0;
                float r1 = sunR * 1.25f;
                float r2 = sunR * 1.60f;
                canvas.drawLine(
                        sx + (float) Math.cos(ang) * r1, sy + (float) Math.sin(ang) * r1,
                        sx + (float) Math.cos(ang) * r2, sy + (float) Math.sin(ang) * r2, paint);
            }

            paint.setStyle(Paint.Style.FILL);
            LinearGradient sunGrad = new LinearGradient(sx, sy - sunR, sx, sy + sunR,
                    new int[]{0xFFFDE047, 0xFFF59E0B}, null, Shader.TileMode.CLAMP);
            paint.setShader(sunGrad);
            canvas.drawCircle(sx, sy, sunR, paint);
            paint.setShader(null);
        } else if (!isDay && !fullCloud) {
            float moonR = partlyCloudy ? size * 0.38f : size * 0.48f;
            float mx = partlyCloudy ? cx + size * 0.18f : cx;
            float my = partlyCloudy ? cy - size * 0.18f : cy;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFDE68A);
            canvas.drawCircle(mx, my, moonR, paint);
            paint.setColor(0xFF111827);
            canvas.drawCircle(mx + moonR * 0.42f, my - moonR * 0.25f, moonR * 0.85f, paint);
        }

        if (partlyCloudy || fullCloud) {
            float clX = partlyCloudy ? cx - size * 0.08f : cx;
            float clY = partlyCloudy ? cy + size * 0.16f : cy;
            float clR = size * 0.32f;

            paint.setStyle(Paint.Style.FILL);
            LinearGradient cloudGrad = new LinearGradient(
                    clX, clY - clR, clX, clY + clR * 0.8f,
                    new int[]{0xFFFFFFFF, 0xFFBFDBFE}, null, Shader.TileMode.CLAMP);
            paint.setShader(cloudGrad);
            canvas.drawCircle(clX - clR * 0.55f, clY + clR * 0.15f, clR * 0.65f, paint);
            canvas.drawCircle(clX + clR * 0.05f, clY - clR * 0.18f, clR * 0.82f, paint);
            canvas.drawCircle(clX + clR * 0.68f, clY + clR * 0.15f, clR * 0.62f, paint);
            canvas.drawRoundRect(
                    new RectF(clX - clR * 1.18f, clY - clR * 0.10f, clX + clR * 1.28f, clY + clR * 0.78f),
                    clR * 0.44f, clR * 0.44f, paint);
            paint.setShader(null);

            if (hasRain) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(Math.max(2.5f, size * 0.07f));
                paint.setColor(0xFF38BDF8);
                for (int i = -1; i <= 1; i++) {
                    float rx = clX + i * clR * 0.55f;
                    float ry = clY + clR * 0.95f;
                    canvas.drawLine(rx, ry, rx - clR * 0.18f, ry + clR * 0.45f, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }

    private void drawPlayPauseGlyph(Canvas canvas, float cx, float cy, float r, boolean playing) {
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        if (playing) {
            float barW = r * 0.34f;
            float barH = r * 1.05f;
            float gap = r * 0.24f;
            canvas.drawRoundRect(new RectF(cx - gap - barW, cy - barH / 2f, cx - gap, cy + barH / 2f), 3f, 3f, paint);
            canvas.drawRoundRect(new RectF(cx + gap, cy - barH / 2f, cx + gap + barW, cy + barH / 2f), 3f, 3f, paint);
        } else {
            Path p = new Path();
            p.moveTo(cx - r * 0.35f, cy - r * 0.75f);
            p.lineTo(cx + r * 0.75f, cy);
            p.lineTo(cx - r * 0.35f, cy + r * 0.75f);
            p.close();
            canvas.drawPath(p, paint);
        }
    }

    private void drawPrevNextIcon(Canvas canvas, float cx, float cy, float r, boolean isPrev, int color) {
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        Path p = new Path();
        if (isPrev) {
            p.moveTo(cx + r * 0.65f, cy - r * 0.75f);
            p.lineTo(cx - r * 0.35f, cy);
            p.lineTo(cx + r * 0.65f, cy + r * 0.75f);
            p.close();
            canvas.drawPath(p, paint);
            canvas.drawRoundRect(new RectF(cx - r * 0.75f, cy - r * 0.75f, cx - r * 0.44f, cy + r * 0.75f), 2f, 2f, paint);
        } else {
            p.moveTo(cx - r * 0.65f, cy - r * 0.75f);
            p.lineTo(cx + r * 0.35f, cy);
            p.lineTo(cx - r * 0.65f, cy + r * 0.75f);
            p.close();
            canvas.drawPath(p, paint);
            canvas.drawRoundRect(new RectF(cx + r * 0.44f, cy - r * 0.75f, cx + r * 0.75f, cy + r * 0.75f), 2f, 2f, paint);
        }
    }
}
