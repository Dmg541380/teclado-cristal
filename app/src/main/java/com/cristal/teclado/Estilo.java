package com.cristal.teclado;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Todo lo visual y sonoro del teclado. Un "tema" es una copia de estos valores. */
public final class Estilo {

    static final int FORMA_REDONDA = 0, FORMA_RECT = 1, FORMA_SIN_FONDO = 2;
    static final int COLOR_ARCOIRIS = 0, COLOR_FIJO = 1, COLOR_ALEATORIO = 2, COLOR_AURA = 3;

    // ---- colores ----
    int fondoA, fondoB, tecla, especial, texto, textoEsp, borde, barra;
    boolean velo = true, grano = true, adaptativo, dinamico;
    // ---- diseño ----
    int forma = FORMA_REDONDA, radio = 45, separacion = 5, anchura = 100, opacidad = 100, letra = 100, simbolos = 100, altura = 100;
    // ---- efectos ----
    boolean iluminar = true, onda = true, chispas, destello = true, rebote, escala = true, glow = false,
        neon, pulso, gota, estrellas, corazones, confeti, torcer = true;
    int modoColor = COLOR_ARCOIRIS, color = Color.rgb(79, 163, 255), intensidad = 100, duracion = 100;
    // ---- sonido y vibración ----
    int skin; // 0 = sin máscara; si no, la máscara dibuja las teclas (ver Skins)
    boolean sonido, vibrar = true;
    int tipoSonido = 1, volumen = 60, vibInt = 45;

    // ---- no forman parte del tema (diseño de filas y texto) ----
    boolean filaNumeros, filaAccesos;
    String espacio = "espacio";

    Estilo() { cafe(this); }

    // ================= presets =================
    static final LinkedHashMap<String, Estilo> PRESETS = new LinkedHashMap<>();
    static {
        PRESETS.put("iOS Liquid", skin(Skins.IOS, "iluminar,escala", Color.rgb(255, 240, 232), COLOR_FIJO));
        PRESETS.put("Aura", con(aura(), "iluminar,onda,neon,torcer,escala"));
        PRESETS.put("Fighter Toy", skin(Skins.FIGHTER, "iluminar,torcer,escala,destello", Color.rgb(255, 255, 255), COLOR_ARCOIRIS));
        PRESETS.put("Girlie", skin(Skins.GIRLIE, "iluminar,corazones,torcer,escala", Color.rgb(255, 111, 181), COLOR_FIJO));
        PRESETS.put("Kawaii Candy", skin(Skins.KAWAII, "iluminar,estrellas,torcer,rebote", Color.rgb(255, 130, 200), COLOR_ARCOIRIS));
        PRESETS.put("Visão Noturna", skin(Skins.NOCTURNA, "iluminar,gota,torcer,escala", Color.rgb(170, 255, 210), COLOR_FIJO));
        PRESETS.put("T.E.R.M.I.N.A.L.", skin(Skins.TERMINAL, "iluminar,torcer,escala", Color.rgb(30, 255, 70), COLOR_FIJO));
        PRESETS.put("Tron Legacy", skin(Skins.TRON, "iluminar,neon,torcer,escala", Color.rgb(255, 170, 30), COLOR_FIJO));
        PRESETS.put("Classic Gim OLED", skin(Skins.GIM, "iluminar,torcer,escala", Color.rgb(255, 255, 255), COLOR_ARCOIRIS));
        PRESETS.put("BLNYLW.", skin(Skins.BLNYLW, "iluminar,torcer,escala", Color.rgb(255, 200, 70), COLOR_FIJO));
        PRESETS.put("Cherry RGB", skin(Skins.CHERRY, "iluminar,neon,torcer,escala", Color.rgb(255, 255, 255), COLOR_ARCOIRIS));
        PRESETS.put("Neón Arcoíris", skin(Skins.NEON, "iluminar,neon,pulso,torcer", Color.rgb(255, 255, 255), COLOR_ARCOIRIS));
        PRESETS.put("Luz Azul", skin(Skins.LUZ_AZUL, "iluminar,neon,gota,torcer", Color.rgb(60, 200, 255), COLOR_FIJO));
        PRESETS.put("RGB Mecánico", skin(Skins.RGB, "iluminar,onda,torcer,escala", Color.rgb(255, 255, 255), COLOR_ARCOIRIS));
        PRESETS.put("Blanco Naranja", skin(Skins.BLANCO, "iluminar,torcer,escala", Color.rgb(255, 130, 50), COLOR_FIJO));
        PRESETS.put("Cristal Minimal", con(cristalMinimal(), "iluminar,destello,torcer,escala"));
        PRESETS.put("Neon", con(neon(), "iluminar,neon,pulso,torcer"));
        PRESETS.put("Aurora", con(aurora(), "iluminar,onda,estrellas,torcer,escala"));
        PRESETS.put("Océano", con(oceano(), "iluminar,gota,pulso,torcer,escala"));
        PRESETS.put("Fuego", con(fuego(), "iluminar,chispas,torcer,escala"));
        PRESETS.put("Fiesta", con(fiesta(), "iluminar,onda,confeti,rebote,torcer"));
        PRESETS.put("Anime", con(anime(), "iluminar,corazones,estrellas,rebote,torcer"));
        PRESETS.put("Liquid Glass", con(liquid(), "iluminar,destello,gota,glow,torcer"));
        PRESETS.put("Glass White", con(glassWhite(), "iluminar,gota,torcer,escala"));
        PRESETS.put("AMOLED Dark", con(amoled(), "iluminar,neon,torcer,escala"));
        PRESETS.put("Minimal Light", con(minimalLight(), "iluminar,torcer,escala"));
        PRESETS.put("Minimal Dark", con(minimalDark(), "iluminar,torcer,escala"));
        PRESETS.put("Café (foto)", con(base(), "iluminar,onda,destello,torcer,escala"));
        PRESETS.put("Dynamic Colors", con(dinamicos(), "iluminar,onda,torcer,escala"));
        PRESETS.put("Automático", con(auto(), "iluminar,onda,torcer,escala"));
    }

    /** Deja encendidos solo los efectos de la lista (separados por coma). */
    private static Estilo con(Estilo e, String lista) {
        e.iluminar = e.onda = e.chispas = e.destello = e.rebote = e.escala = e.glow = false;
        e.neon = e.pulso = e.gota = e.estrellas = e.corazones = e.confeti = e.torcer = false;
        for (String n : lista.split(",")) {
            switch (n) {
                case "iluminar": e.iluminar = true; break; case "onda": e.onda = true; break;
                case "chispas": e.chispas = true; break; case "destello": e.destello = true; break;
                case "rebote": e.rebote = true; break; case "escala": e.escala = true; break;
                case "glow": e.glow = true; break; case "neon": e.neon = true; break;
                case "pulso": e.pulso = true; break; case "gota": e.gota = true; break;
                case "estrellas": e.estrellas = true; break; case "corazones": e.corazones = true; break;
                case "confeti": e.confeti = true; break; case "torcer": e.torcer = true; break;
            }
        }
        return e;
    }

    /** Una máscara completa: la forma y los colores de cada tecla los pone Skins; aquí van panel, barra y efectos. */
    private static Estilo skin(int id, String fx, int luz, int modo) {
        Skins.Def d = Skins.def(id);
        Estilo e = con(base(), fx);
        e.skin = id; e.fondoA = d.panelA; e.fondoB = d.panelB; e.forma = FORMA_RECT; e.radio = d.radio;
        e.velo = false; e.grano = false; e.opacidad = 100; e.separacion = d.estilo == Skins.KEYCAP ? 4 : 5;
        e.borde = id == Skins.IOS ? Color.argb(50, 255, 255, 255) : 0;
        e.modoColor = modo; e.color = luz;
        int t = Skins.relleno(id, "a", 1, .3f), s = Skins.relleno(id, "shift", 2, 0f);
        e.tecla = t != 0 ? t : Color.argb(40, 255, 255, 255); e.especial = s != 0 ? s : e.tecla;
        e.texto = Skins.texto(id, "a", 1, .3f);
        float lum = (Color.red(d.panelA) * .3f + Color.green(d.panelA) * .59f + Color.blue(d.panelA) * .11f);
        boolean oscuro = lum < 140 || Color.alpha(d.panelA) < 200;
        e.textoEsp = oscuro ? Color.WHITE : Color.rgb(50, 40, 50);
        e.barra = oscuro ? Color.argb(id == Skins.IOS ? 90 : 38, 255, 255, 255) : Color.argb(130, 255, 255, 255);
        return e;
    }

    /** El look del logo: cristal azul y violeta sobre fondo oscuro. */
    private static Estilo aura() {
        Estilo e = base();
        e.fondoA = Color.argb(215, 14, 16, 40); e.fondoB = Color.argb(228, 26, 12, 54);
        e.tecla = Color.argb(48, 140, 160, 255); e.especial = Color.argb(80, 90, 70, 200);
        e.texto = Color.WHITE; e.textoEsp = Color.argb(235, 205, 215, 255); e.borde = Color.argb(90, 150, 170, 255);
        e.barra = Color.argb(44, 140, 160, 255); e.modoColor = COLOR_AURA; e.color = Color.rgb(110, 120, 255);
        return e;
    }

    private static Estilo oceano() {
        Estilo e = base();
        e.fondoA = Color.argb(225, 6, 40, 62); e.fondoB = Color.argb(228, 4, 24, 48);
        e.tecla = Color.argb(50, 120, 220, 255); e.especial = Color.argb(80, 20, 90, 140);
        e.texto = Color.WHITE; e.textoEsp = Color.rgb(190, 235, 255); e.borde = Color.argb(80, 120, 220, 255);
        e.barra = Color.argb(46, 120, 220, 255); e.modoColor = COLOR_FIJO; e.color = Color.rgb(60, 220, 230);
        return e;
    }

    private static Estilo fuego() {
        Estilo e = base();
        e.fondoA = Color.argb(228, 38, 10, 8); e.fondoB = Color.argb(230, 22, 8, 10);
        e.tecla = Color.argb(48, 255, 150, 90); e.especial = Color.argb(80, 140, 40, 20);
        e.texto = Color.WHITE; e.textoEsp = Color.rgb(255, 215, 190); e.borde = Color.argb(80, 255, 140, 80);
        e.barra = Color.argb(44, 255, 150, 90); e.modoColor = COLOR_FIJO; e.color = Color.rgb(255, 120, 40);
        return e;
    }

    private static Estilo fiesta() {
        Estilo e = base();
        e.fondoA = Color.argb(228, 22, 12, 40); e.fondoB = Color.argb(230, 12, 10, 30);
        e.tecla = Color.argb(52, 255, 255, 255); e.especial = Color.argb(80, 160, 60, 200);
        e.texto = Color.WHITE; e.textoEsp = Color.WHITE; e.borde = Color.argb(80, 255, 255, 255);
        e.barra = Color.argb(46, 255, 255, 255); e.modoColor = COLOR_ALEATORIO;
        return e;
    }

    private static Estilo base() { return new Estilo(); }

    private static void cafe(Estilo e) {
        e.fondoA = Color.argb(225, 92, 80, 70); e.fondoB = Color.argb(225, 64, 55, 48);
        e.tecla = Color.argb(70, 232, 224, 216); e.especial = Color.argb(120, 40, 34, 30);
        e.texto = Color.WHITE; e.textoEsp = Color.WHITE; e.borde = Color.argb(70, 255, 255, 255);
        e.barra = Color.argb(60, 232, 224, 216); e.velo = true; e.grano = true; e.forma = FORMA_REDONDA;
    }

    private static Estilo auto() { Estilo e = base(); e.adaptativo = true; return e; }

    /** Casi invisible: círculos de vidrio muy suaves sobre el fondo de la app, letras blancas con sombra. */
    private static Estilo cristalMinimal() {
        Estilo e = base();
        e.fondoA = Color.argb(70, 20, 22, 28); e.fondoB = Color.argb(95, 14, 15, 20);
        e.tecla = Color.argb(34, 255, 255, 255); e.especial = Color.argb(60, 255, 255, 255);
        e.texto = Color.WHITE; e.textoEsp = Color.WHITE; e.borde = 0; e.barra = Color.argb(30, 255, 255, 255);
        e.velo = false; e.grano = false; e.forma = FORMA_REDONDA; e.separacion = 6;
        e.onda = true; e.chispas = false; e.destello = false;
        return e;
    }

    private static Estilo glassWhite() {
        Estilo e = base();
        e.fondoA = Color.argb(232, 248, 248, 250); e.fondoB = Color.argb(222, 234, 236, 240);
        e.tecla = Color.argb(215, 255, 255, 255); e.especial = Color.argb(46, 0, 0, 0);
        e.texto = Color.rgb(30, 32, 36); e.textoEsp = Color.rgb(30, 32, 36); e.borde = Color.argb(220, 255, 255, 255);
        e.barra = Color.argb(180, 255, 255, 255); e.forma = FORMA_RECT; e.radio = 45;
        return e;
    }

    private static Estilo liquid() {
        Estilo e = base();
        e.fondoA = Color.argb(150, 255, 255, 255); e.fondoB = Color.argb(120, 226, 232, 245);
        e.tecla = Color.argb(115, 255, 255, 255); e.especial = Color.argb(70, 255, 255, 255);
        e.texto = Color.rgb(20, 24, 30); e.textoEsp = Color.rgb(20, 24, 30); e.borde = Color.argb(235, 255, 255, 255);
        e.barra = Color.argb(110, 255, 255, 255); e.grano = false; e.glow = true; e.forma = FORMA_REDONDA;
        return e;
    }

    private static Estilo amoled() {
        Estilo e = base();
        e.fondoA = Color.BLACK; e.fondoB = Color.BLACK;
        e.tecla = Color.argb(34, 255, 255, 255); e.especial = Color.argb(18, 255, 255, 255);
        e.texto = Color.WHITE; e.textoEsp = Color.argb(200, 255, 255, 255); e.borde = 0;
        e.barra = Color.argb(26, 255, 255, 255); e.velo = false; e.grano = false; e.forma = FORMA_RECT; e.radio = 40;
        return e;
    }

    private static Estilo minimalLight() {
        Estilo e = base();
        e.fondoA = Color.rgb(242, 242, 245); e.fondoB = Color.rgb(236, 236, 240);
        e.tecla = Color.WHITE; e.especial = Color.rgb(220, 222, 228);
        e.texto = Color.rgb(25, 25, 28); e.textoEsp = Color.rgb(25, 25, 28); e.borde = 0;
        e.barra = Color.WHITE; e.velo = false; e.grano = false; e.forma = FORMA_RECT; e.radio = 30;
        e.onda = false; e.chispas = false;
        return e;
    }

    private static Estilo minimalDark() {
        Estilo e = minimalLight();
        e.fondoA = Color.rgb(28, 28, 31); e.fondoB = Color.rgb(24, 24, 27);
        e.tecla = Color.rgb(50, 50, 55); e.especial = Color.rgb(38, 38, 42);
        e.texto = Color.WHITE; e.textoEsp = Color.argb(220, 255, 255, 255); e.barra = Color.rgb(50, 50, 55);
        return e;
    }

    private static Estilo aurora() {
        Estilo e = base();
        e.fondoA = Color.argb(235, 18, 36, 72); e.fondoB = Color.argb(235, 64, 22, 88);
        e.tecla = Color.argb(46, 255, 255, 255); e.especial = Color.argb(70, 0, 0, 0);
        e.texto = Color.WHITE; e.textoEsp = Color.WHITE; e.borde = Color.argb(70, 160, 220, 255);
        e.barra = Color.argb(40, 255, 255, 255); e.modoColor = COLOR_ARCOIRIS; e.chispas = true;
        return e;
    }

    private static Estilo neon() {
        Estilo e = base();
        e.fondoA = Color.rgb(8, 8, 16); e.fondoB = Color.rgb(12, 6, 22);
        e.tecla = Color.argb(20, 0, 255, 240); e.especial = Color.argb(20, 255, 0, 200);
        e.texto = Color.rgb(130, 255, 245); e.textoEsp = Color.rgb(255, 130, 230); e.borde = Color.argb(210, 0, 255, 240);
        e.barra = Color.argb(30, 0, 255, 240); e.velo = false; e.grano = false; e.forma = FORMA_RECT; e.radio = 35;
        e.modoColor = COLOR_FIJO; e.color = Color.rgb(0, 255, 240); e.glow = true;
        return e;
    }

    private static Estilo anime() {
        Estilo e = base();
        e.fondoA = Color.argb(240, 255, 226, 238); e.fondoB = Color.argb(240, 232, 224, 255);
        e.tecla = Color.argb(205, 255, 255, 255); e.especial = Color.argb(160, 255, 190, 215);
        e.texto = Color.rgb(96, 62, 116); e.textoEsp = Color.rgb(150, 60, 110); e.borde = Color.argb(170, 255, 170, 200);
        e.barra = Color.argb(185, 255, 255, 255); e.chispas = true; e.modoColor = COLOR_FIJO; e.color = Color.rgb(255, 120, 175);
        return e;
    }

    private static Estilo dinamicos() { Estilo e = minimalDark(); e.dinamico = true; return e; }

    /** Colores que se usan de verdad al dibujar (resuelve Automático y Dynamic Colors). */
    Estilo resolver(Context c) {
        boolean noche = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        Estilo r = copia();
        if (adaptativo) {
            Estilo p = noche ? base() : glassWhite();
            r.copiarColores(p);
        } else if (dinamico && android.os.Build.VERSION.SDK_INT >= 31) {
            try {
                int acc = c.getColor(noche ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
                int n1 = c.getColor(noche ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_50);
                int n2 = c.getColor(noche ? android.R.color.system_neutral2_800 : android.R.color.system_neutral2_100);
                int k = c.getColor(noche ? android.R.color.system_accent2_800 : android.R.color.system_accent2_50);
                int ks = c.getColor(noche ? android.R.color.system_accent1_700 : android.R.color.system_accent1_100);
                int tx = c.getColor(noche ? android.R.color.system_neutral1_50 : android.R.color.system_neutral1_900);
                r.fondoA = n1; r.fondoB = n2; r.tecla = k; r.especial = ks; r.texto = tx; r.textoEsp = tx;
                r.barra = k; r.borde = 0; r.color = acc;
                if (r.modoColor != COLOR_ARCOIRIS) r.modoColor = COLOR_FIJO;
            } catch (Exception ignored) {}
        }
        // opacidad general sobre el fondo
        float o = Math.max(.3f, Math.min(1f, opacidad / 100f));
        r.fondoA = conAlfa(r.fondoA, (int) (Color.alpha(r.fondoA) * o));
        r.fondoB = conAlfa(r.fondoB, (int) (Color.alpha(r.fondoB) * o));
        return r;
    }

    static int conAlfa(int c, int a) { return Color.argb(Math.max(0, Math.min(255, a)), Color.red(c), Color.green(c), Color.blue(c)); }

    private void copiarColores(Estilo p) {
        fondoA = p.fondoA; fondoB = p.fondoB; tecla = p.tecla; especial = p.especial; texto = p.texto; textoEsp = p.textoEsp;
        borde = p.borde; barra = p.barra; velo = p.velo; grano = p.grano;
    }

    Estilo copia() {
        try { Estilo e = desdeJson(aJson()); e.filaNumeros = filaNumeros; e.filaAccesos = filaAccesos; e.espacio = espacio; return e; }
        catch (Exception ex) { return new Estilo(); }
    }

    // ================= guardar / leer =================
    JSONObject aJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("fondoA", fondoA).put("fondoB", fondoB).put("tecla", tecla).put("especial", especial).put("texto", texto)
            .put("textoEsp", textoEsp).put("borde", borde).put("barra", barra).put("velo", velo).put("grano", grano)
            .put("adaptativo", adaptativo).put("dinamico", dinamico).put("forma", forma).put("radio", radio)
            .put("separacion", separacion).put("anchura", anchura).put("opacidad", opacidad).put("letra", letra)
            .put("simbolos", simbolos).put("altura", altura).put("iluminar", iluminar).put("onda", onda)
            .put("chispas", chispas).put("destello", destello).put("rebote", rebote).put("escala", escala).put("halo", glow)
            .put("neon", neon).put("pulso", pulso).put("gota", gota).put("estrellas", estrellas).put("corazones", corazones).put("confeti", confeti).put("torcer", torcer).put("skin", skin)
            .put("modoColor", modoColor).put("color", color).put("intensidad", intensidad).put("duracion", duracion)
            .put("sonido", sonido).put("tipoSonido", tipoSonido).put("volumen", volumen).put("vibrar", vibrar).put("vibInt", vibInt);
        return o;
    }

    static Estilo desdeJson(JSONObject o) {
        Estilo e = new Estilo();
        e.fondoA = o.optInt("fondoA", e.fondoA); e.fondoB = o.optInt("fondoB", e.fondoB); e.tecla = o.optInt("tecla", e.tecla);
        e.especial = o.optInt("especial", e.especial); e.texto = o.optInt("texto", e.texto); e.textoEsp = o.optInt("textoEsp", e.textoEsp);
        e.borde = o.optInt("borde", e.borde); e.barra = o.optInt("barra", e.barra); e.velo = o.optBoolean("velo", e.velo);
        e.grano = o.optBoolean("grano", e.grano); e.adaptativo = o.optBoolean("adaptativo", e.adaptativo);
        e.dinamico = o.optBoolean("dinamico", e.dinamico); e.forma = o.optInt("forma", e.forma); e.radio = o.optInt("radio", e.radio);
        e.separacion = o.optInt("separacion", e.separacion); e.anchura = o.optInt("anchura", e.anchura);
        e.opacidad = o.optInt("opacidad", e.opacidad); e.letra = o.optInt("letra", e.letra); e.simbolos = o.optInt("simbolos", e.simbolos);
        e.altura = o.optInt("altura", e.altura); e.iluminar = o.optBoolean("iluminar", e.iluminar); e.onda = o.optBoolean("onda", e.onda);
        e.chispas = o.optBoolean("chispas", e.chispas); e.destello = o.optBoolean("destello", e.destello);
        e.rebote = o.optBoolean("rebote", e.rebote); e.escala = o.optBoolean("escala", e.escala); e.glow = o.optBoolean("halo", e.glow);
        e.neon = o.optBoolean("neon", e.neon); e.pulso = o.optBoolean("pulso", e.pulso); e.gota = o.optBoolean("gota", e.gota);
        e.estrellas = o.optBoolean("estrellas", e.estrellas); e.corazones = o.optBoolean("corazones", e.corazones); e.confeti = o.optBoolean("confeti", e.confeti); e.torcer = o.optBoolean("torcer", e.torcer); e.skin = o.optInt("skin", e.skin);
        e.modoColor = o.optInt("modoColor", e.modoColor); e.color = o.optInt("color", e.color);
        e.intensidad = o.optInt("intensidad", e.intensidad); e.duracion = o.optInt("duracion", e.duracion);
        e.sonido = o.optBoolean("sonido", e.sonido); e.tipoSonido = o.optInt("tipoSonido", e.tipoSonido);
        e.volumen = o.optInt("volumen", e.volumen); e.vibrar = o.optBoolean("vibrar", e.vibrar); e.vibInt = o.optInt("vibInt", e.vibInt);
        if (e.opacidad > 100) e.opacidad = 100;
        return e;
    }

    /** El estilo actual vive en la preferencia "estilo" (JSON). */
    static Estilo actual(SharedPreferences p) {
        Estilo e;
        try { e = desdeJson(new JSONObject(p.getString("estilo", "{}"))); }
        catch (Exception ex) { e = new Estilo(); }
        if (!p.contains("estilo") || !p.getBoolean("iosDefecto", false)) { // primera vez (o actualización 2.2): iOS Liquid
            e = PRESETS.get("iOS Liquid").copia();
            p.edit().putBoolean("iosDefecto", true).putBoolean("emojiFila", true).putString("estilo", e.aJsonSeguro()).apply();
        }
        e.filaNumeros = p.getBoolean("filaNumeros", false);
        e.filaAccesos = p.getBoolean("filaAccesos", false);
        String s = p.getString("espacio", "espacio");
        e.espacio = s == null ? "" : s;
        return e;
    }

    String aJsonSeguro() { try { return aJson().toString(); } catch (Exception ex) { return "{}"; } }

    void guardar(SharedPreferences p) {
        try { p.edit().putString("estilo", aJson().toString()).apply(); } catch (Exception ignored) {}
    }

    // ================= temas guardados =================
    static List<String> misTemas(SharedPreferences p) {
        List<String> out = new ArrayList<>();
        try {
            JSONObject o = new JSONObject(p.getString("misTemas", "{}"));
            JSONArray n = o.names();
            if (n != null) for (int i = 0; i < n.length(); i++) out.add(n.getString(i));
        } catch (Exception ignored) {}
        java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    static Estilo temaGuardado(SharedPreferences p, String nombre) {
        try { return desdeJson(new JSONObject(p.getString("misTemas", "{}")).getJSONObject(nombre)); }
        catch (Exception e) { return null; }
    }

    static void guardarTema(SharedPreferences p, String nombre, Estilo e) {
        try {
            JSONObject o = new JSONObject(p.getString("misTemas", "{}"));
            o.put(nombre, e.aJson());
            p.edit().putString("misTemas", o.toString()).apply();
        } catch (Exception ignored) {}
    }

    static void borrarTema(SharedPreferences p, String nombre) {
        try {
            JSONObject o = new JSONObject(p.getString("misTemas", "{}"));
            o.remove(nombre);
            p.edit().putString("misTemas", o.toString()).apply();
        } catch (Exception ignored) {}
    }
}
