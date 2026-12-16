package com.cristal.teclado;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.VibrationEffect;
import android.os.Vibrator;

import java.util.Random;

/** Sonidos (sintetizados, sin archivos) y vibración del teclado. */
final class Respuesta {

    static final String[] SONIDOS = {"Sistema", "Suave", "Clic", "Máquina de escribir", "Burbuja", "Madera"};
    static final int TIPO_LETRA = 0, TIPO_ESPECIAL = 1, TIPO_BORRAR = 2, TIPO_ENVIAR = 3, TIPO_ESPACIO = 4;

    private final Context ctx;
    private final AudioManager audio;
    private final Vibrator vib;
    private final AudioTrack[][] pistas = new AudioTrack[SONIDOS.length][5];
    private static final int RATE = 44100;

    Respuesta(Context c) {
        ctx = c.getApplicationContext();
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        vib = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
    }

    private final android.os.HandlerThread hiloSonido = new android.os.HandlerThread("sonido-teclado");
    private android.os.Handler hSon;

    void tocar(Estilo e, SharedPreferences p, int tipo) {
        if (e.sonido) {
            if (hSon == null) { hiloSonido.start(); hSon = new android.os.Handler(hiloSonido.getLooper()); }
            final int s = e.tipoSonido, v = e.volumen;
            hSon.post(() -> sonar(s, tipo, v));
        }
        if (e.vibrar) vibrar(p, tipo, e.vibInt);
    }

    // ---------- vibración ----------
    void vibrar(SharedPreferences p, int tipo, int intensidad) {
        if (vib == null || !vib.hasVibrator()) return;
        String clave = tipo == TIPO_BORRAR ? "vibBorrar" : tipo == TIPO_ENVIAR ? "vibEnviar" : tipo == TIPO_LETRA ? "vibLetras" : "vibEspeciales";
        if (!p.getBoolean(clave, true)) return;
        int amp = Math.max(1, Math.min(255, (int) (intensidad * 2.2f)));
        long ms = tipo == TIPO_ENVIAR ? 22 : tipo == TIPO_BORRAR ? 12 : 9;
        try {
            if (vib.hasAmplitudeControl()) vib.vibrate(VibrationEffect.createOneShot(ms, amp));
            else vib.vibrate(VibrationEffect.createOneShot(Math.max(5, ms * intensidad / 60), VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {}
    }

    // ---------- sonido ----------
    void sonar(int sonido, int tipo, int volumen) {
        if (audio == null || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return; // respeta el modo silencio
        float vol = Math.max(0, Math.min(1, volumen / 100f));
        if (sonido <= 0) {
            int fx = tipo == TIPO_BORRAR ? AudioManager.FX_KEYPRESS_DELETE : tipo == TIPO_ESPACIO ? AudioManager.FX_KEYPRESS_SPACEBAR
                : tipo == TIPO_ENVIAR ? AudioManager.FX_KEYPRESS_RETURN : AudioManager.FX_KEYPRESS_STANDARD;
            audio.playSoundEffect(fx, vol);
            return;
        }
        if (sonido >= SONIDOS.length) return;
        try {
            AudioTrack t = pistas[sonido][tipo];
            if (t == null) { t = crear(sonido, tipo); pistas[sonido][tipo] = t; }
            if (t == null) return;
            t.setVolume(vol * 0.8f);
            if (t.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) t.stop();
            t.reloadStaticData();
            t.play();
        } catch (Exception ignored) {}
    }

    private AudioTrack crear(int sonido, int tipo) {
        short[] pcm = sintetizar(sonido, tipo);
        AudioTrack t = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.length * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build();
        t.write(pcm, 0, pcm.length);
        return t;
    }

    /** Genera el sonido: tono + ruido con envolvente corta. Las teclas especiales suenan un poco más graves. */
    static short[] sintetizar(int sonido, int tipo) {
        float grave = tipo == TIPO_ESPACIO ? .75f : tipo == TIPO_BORRAR ? .85f : tipo == TIPO_ENVIAR ? .7f : tipo == TIPO_ESPECIAL ? .9f : 1f;
        float dur; float f0; float ruido; float caida;
        switch (sonido) {
            case 1: dur = .045f; f0 = 520; ruido = .15f; caida = 70; break;   // suave
            case 2: dur = .022f; f0 = 2400; ruido = .55f; caida = 220; break; // clic
            case 3: dur = .06f; f0 = 1500; ruido = .85f; caida = 90; break;   // máquina de escribir
            case 4: dur = .07f; f0 = 380; ruido = .05f; caida = 45; break;    // burbuja (sube de tono)
            default: dur = .05f; f0 = 760; ruido = .3f; caida = 110;          // madera
        }
        int n = (int) (RATE * dur);
        short[] out = new short[n];
        Random r = new Random(sonido * 31 + tipo);
        double fase = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            float f = f0 * grave * (sonido == 4 ? (1 + t * 14) : 1);
            fase += 2 * Math.PI * f / RATE;
            float env = (float) Math.exp(-t * caida) * Math.min(1f, i / 40f);
            float s = (float) Math.sin(fase) * (1 - ruido) + (r.nextFloat() * 2 - 1) * ruido;
            if (sonido == 5) s += (float) Math.sin(fase * 2.7) * .3f; // armónico de madera
            out[i] = (short) (Math.max(-1, Math.min(1, s * env * .6f)) * Short.MAX_VALUE);
        }
        return out;
    }

    void liberar() {
        if (hSon != null) { hSon.post(this::liberarPistas); return; }
        liberarPistas();
    }

    private void liberarPistas() {
        for (AudioTrack[] fila : pistas) for (int i = 0; i < fila.length; i++) if (fila[i] != null) { try { fila[i].release(); } catch (Exception ignored) {} fila[i] = null; }
    }
}
