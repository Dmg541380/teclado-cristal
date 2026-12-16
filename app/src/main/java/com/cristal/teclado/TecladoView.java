package com.cristal.teclado;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Camera;
import android.graphics.Matrix;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Aura Keyboard: teclado dibujado a mano con temas, barra inteligente, efectos y gestos. */
public class TecladoView extends View {

    public interface Listener {
        void onTecla(Tecla t);
        void onTeclaLarga(Tecla t);
        void onSugerencia(int i);
        void onCursor(int pasos);
        void onHerramienta(String id);
        void onBorrarPalabra();
        void onGestoBarra(int direccion); // -1 = deshacer, +1 = rehacer
        void onDeslizar(float[] xs, float[] ys, int n); // palabra escrita deslizando el dedo
    }

    static final int T_CHAR = 0, T_SHIFT = 1, T_DEL = 2, T_SPACE = 3, T_RETURN = 4, T_MODO = 5, T_MIC = 6, T_SUG = 7,
        T_PUNTO = 8, T_BARRA = 9, T_TOOL = 10, T_ATAJO = 11, T_CHEV = 12;

    public static class Tecla {
        int tipo; String label = "", texto = "", alt, modo, accion = "", tool, num; String[] alts;
        float cols = 1; boolean circulo = true, oscura;
        final RectF celda = new RectF(), forma = new RectF();
        final Path clip = new Path();
        float r, glow; int luz; long rippleT = -1, pulsoT = -1, sueltaT = -1; boolean apretada; float rx, ry2; int sug = -1; int fila;
    }

    static final String MODO_ABC = "abc", MODO_123 = "123", MODO_SYM = "sym", MODO_EMOJI = "emoji";

    private static final String[] FILA_EMOJI = {"😂","🔥","🙏","❤️","✅","😎","👍","⌄"};
    private static final String[] FILA_NUM = {"1","2","3","4","5","6","7","8","9","0"};
    private static final String[][] ABC = {
        {"q","w","e","r","t","y","u","i","o","p"},
        {"a","s","d","f","g","h","j","k","l","ñ"},
        {"⇧","z","x","c","v","b","n","m","⌫"},
        {"#123","#emoji","#",",","."," ","⏎"}};
    private static final String[][] NUM = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"-","/",":",";","(",")","$","&","@","#"},
        {"#sym",".",",","?","!","'","¿","¡","⌫"},
        {"#abc","#emoji"," ",".","⏎"}};
    private static final String[][] SYM = {
        {"[","]","{","}","#","%","^","*","+","="},
        {"_","\\","|","~","<",">","€","£","¥","•"},
        {"#123",".",",","?","!","'","¿","¡","⌫"},
        {"#abc","#emoji"," ",".","⏎"}};
    private static final String[][] EMOJI = {
        {"😂","🤣","😍","🥰","😘","😊","😎","🤔"},
        {"😅","😭","🥹","😡","😴","🥳","❤️","💜"},
        {"🔥","✨","👍","🙌","👏","🙏","💪","💯"},
        {"#abc"," ","⌫"}};

    static final int[] ARCOIRIS = {
        Color.rgb(79, 163, 255), Color.rgb(76, 224, 138), Color.rgb(255, 216, 77), Color.rgb(255, 154, 61),
        Color.rgb(255, 111, 181), Color.rgb(178, 124, 255), Color.rgb(61, 224, 230), Color.rgb(255, 90, 90)};

    private final Listener listener;
    private final SharedPreferences prefs;
    private final Respuesta respuesta;
    private final float dp;
    private Estilo est = new Estilo();   // lo que eligió el usuario
    private Estilo col = new Estilo();   // colores ya resueltos (automático / dinámico / opacidad)
    private final List<Tecla> teclas = new ArrayList<>();
    private final Tecla[] sugs = new Tecla[3];
    private String[][] filasAct = ABC;
    private String modo = MODO_ABC;
    private boolean shift = true, caps = false;
    private String retorno = "continuar";
    private String[] textoSug = {"", "", ""};
    private boolean literal;
    private long sugT;
    private float filaH = 54, areaFilas = 216;
    private boolean deslizar = true, gActivo; private int gn; private long gFin = -1;
    private final float[] gx = new float[600], gy = new float[600];
    private final Path gPath = new Path();
    private boolean pOn; private Tecla pKey; private String[] pAlts; private int pSel; private float pL, pT, pCW, pH;
    private boolean vistaPrevia = true;
    private static final Typeface TF_REG = Typeface.create("sans-serif", Typeface.NORMAL), TF_MED = Typeface.create("sans-serif-medium", Typeface.NORMAL), TF_ITA = Typeface.create("sans-serif", Typeface.ITALIC);
    private Shader shPanel, shVelo; private int shPanelA, shPanelB; private float shPanelT, shPanelH;

    // barra inteligente
    private boolean barraAbierta;
    private List<String> herramientas = new ArrayList<>();
    private List<String[]> accesos = new ArrayList<>();
    private float barScroll, barScrollMax;
    private final RectF zonaTools = new RectF();
    private boolean gestoCursor = true, gestoBorrar = true, gestoBarra = true;

    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBorde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTexto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pIcono = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final HashMap<Integer, Shader[]> shaders = new HashMap<>();
    private BitmapShader shGrano;
    private final RectF panel = new RectF();
    private final Path panelPath = new Path();
    private final Path tmp = new Path();
    private final RectF tmpR = new RectF();
    private int navInset = 0;
    private int siguienteColor = 0;
    private final Random rnd = new Random();
    private final Camera camara = new Camera();
    private final Matrix mat = new Matrix();
    static final int[] AURA = {
        Color.rgb(64, 128, 255), Color.rgb(96, 92, 255), Color.rgb(150, 90, 255), Color.rgb(190, 90, 255),
        Color.rgb(235, 90, 230), Color.rgb(70, 200, 255)};
    private int[] paleta() { return col.modoColor == Estilo.COLOR_ARCOIRIS ? ARCOIRIS : col.modoColor == Estilo.COLOR_AURA ? AURA : null; }

    private static class Onda { float x, y; long t; int color; }
    private static class Chispa { float x, y, vx, vy, r, rot, g; long t; int color; int forma; } // forma: 0 punto, 1 estrella, 2 corazón, 3 confeti
    private static class Anillo { float x, y, r0, r1; long t; int color; float grosor; }
    private final List<Anillo> anillos = new ArrayList<>();
    private final List<Onda> ondas = new ArrayList<>();
    private final List<Chispa> chispas = new ArrayList<>();
    private long barridoT = -1;
    private long ultimoFrame;

    private static class Toque { Tecla t; boolean hecho; float x0, y0; int pasos; Runnable largo; float scroll0; boolean arrastre; boolean glide; boolean popup; }
    private final SparseArray<Toque> toques = new SparseArray<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable barrido = new Runnable() {
        @Override public void run() { barridoT = SystemClock.uptimeMillis(); invalidate(); }
    };

    public TecladoView(Context c, SharedPreferences prefs, Listener l) {
        super(c);
        listener = l;
        this.prefs = prefs;
        respuesta = new Respuesta(c);
        dp = c.getResources().getDisplayMetrics().density;
        pBorde.setStyle(Paint.Style.STROKE);
        pBorde.setStrokeWidth(1f * dp);
        pTexto.setTextAlign(Paint.Align.CENTER);
        pTexto.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        pIcono.setStyle(Paint.Style.STROKE);
        pIcono.setStrokeWidth(1.8f * dp);
        pIcono.setStrokeCap(Paint.Cap.ROUND);
        pIcono.setStrokeJoin(Paint.Join.ROUND);
        recargar();
        setOnApplyWindowInsetsListener((v, ins) -> {
            int b = ins.getSystemWindowInsetBottom();
            if (b != navInset) { navInset = b; requestLayout(); }
            return ins;
        });
    }

    // ---------- API ----------
    /** Vuelve a leer estilo, herramientas, accesos y gestos de los ajustes. */
    void recargar() {
        est = Estilo.actual(prefs);
        col = est.resolver(getContext());
        herramientas = Datos.herramientasVisibles(prefs);
        accesos = Datos.accesos(prefs);
        gestoCursor = prefs.getBoolean("gestoCursor", true);
        gestoBorrar = prefs.getBoolean("gestoBorrar", true);
        gestoBarra = prefs.getBoolean("gestoBarra", true);
        deslizar = prefs.getBoolean("deslizar", true);
        vistaPrevia = prefs.getBoolean("vistaPrevia", true);
        barraAbierta = prefs.getBoolean("barraAbierta", false);
        shaders.clear();
        if (prefs.getInt("ramModo", 0) == 0) { if (shGrano == null) crearGrano(); } else shGrano = null;
        construir();
        requestLayout();
        invalidate();
    }
    void setShift(boolean s, boolean c) { if (s != shift || c != caps) { shift = s; caps = c; invalidate(); } }
    void setModo(String m) { if (m.equals(modo)) return; modo = m; construir(); invalidate(); }
    String getModo() { return modo; }
    void setRetorno(String r) { retorno = r; invalidate(); }
    void setSugerencias(String[] s, boolean lit) {
        if (s[0].equals(textoSug[0]) && s[1].equals(textoSug[1]) && s[2].equals(textoSug[2]) && lit == literal) return;
        textoSug = s; literal = lit; sugT = SystemClock.uptimeMillis(); invalidate();
    }
    /** Palabra que se ve ahora en la sugerencia i (0 izquierda, 1 centro, 2 derecha). */
    String sugerencia(int i) { return i >= 0 && i < textoSug.length && textoSug[i] != null ? textoSug[i] : ""; }
    void cerrarBarra() { if (barraAbierta) { barraAbierta = false; construir(); invalidate(); } }
    /** Zona de las filas de teclas (para poner encima los paneles de portapapeles y frases). */
    float topFilas() { return panel.top + 8 * dp + altoSug() + 6 * dp; }
    float altoFilas() { return areaFilas; }
    Estilo colores() { return col; }

    void entrada(boolean animar) {
        h.removeCallbacks(barrido);
        h.postDelayed(barrido, 900);
        if (!animar) {
            animate().cancel();
            setRotationX(0); setRotation(0); setTranslationY(0); setAlpha(1f); setScaleX(1f); setScaleY(1f);
            return;
        }
        setPivotX(getWidth() > 0 ? getWidth() / 2f : getResources().getDisplayMetrics().widthPixels / 2f);
        setPivotY(getHeight() > 0 ? getHeight() : 300 * dp);
        setCameraDistance(9000 * dp);
        setRotationX(38); setRotation(-6); setTranslationY(140 * dp); setAlpha(0f); setScaleX(.9f); setScaleY(.9f);
        animate().rotationX(0).rotation(0).translationY(0).alpha(1).scaleX(1).scaleY(1)
            .setDuration(650).setInterpolator(new DecelerateInterpolator(2.2f)).start();
    }
    void salida() { h.removeCallbacks(barrido); }
    void liberar() { respuesta.liberar(); }
    /** Suelta lo que se puede volver a crear (sonidos, degradados) al cerrar el teclado en modo ahorro. */
    void soltarMemoria() { if (prefs.getInt("ramModo", 0) > 0) { respuesta.liberar(); shaders.clear(); } }
    void avisarCorreccion() {
        if (sugs[1] == null) return;
        sugs[1].glow = .8f; sugs[1].luz = Color.rgb(76, 224, 138); sugs[1].rippleT = SystemClock.uptimeMillis();
        sugs[1].rx = sugs[1].forma.centerX(); sugs[1].ry2 = sugs[1].forma.centerY();
        invalidate();
    }

    @Override protected void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        col = est.resolver(getContext()); shaders.clear(); invalidate();
    }

    private void crearGrano() {
        int n = 96;
        int[] px = new int[n * n];
        Random r = new Random(7);
        for (int i = 0; i < px.length; i++) {
            int v = r.nextInt(100);
            px[i] = v < 50 ? Color.argb(r.nextInt(16), 255, 255, 255) : v < 80 ? Color.argb(r.nextInt(12), 0, 0, 0) : 0;
        }
        shGrano = new BitmapShader(Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    private Shader[] shadersDe(int color) {
        Shader[] s = shaders.get(color);
        if (s != null) return s;
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        s = new Shader[]{
            new RadialGradient(0, 0, 1, new int[]{Color.argb(235, r, g, b), Color.argb(90, r, g, b), Color.argb(0, r, g, b)},
                new float[]{0f, .45f, 1f}, Shader.TileMode.CLAMP),
            new RadialGradient(0, 0, 1, new int[]{Color.argb(240, 255, 255, 255), Color.argb(180, r, g, b), Color.argb(0, r, g, b)},
                new float[]{0f, .35f, .7f}, Shader.TileMode.CLAMP)};
        if (shaders.size() > (prefs.getInt("ramModo", 0) == 0 ? 64 : 12)) shaders.clear();
        shaders.put(color, s);
        return s;
    }

    private int colorToque() {
        switch (col.modoColor) {
            case Estilo.COLOR_FIJO: return col.color;
            case Estilo.COLOR_ALEATORIO: return Color.HSVToColor(new float[]{rnd.nextInt(360), .62f, 1f});
            case Estilo.COLOR_AURA: return AURA[siguienteColor++ % AURA.length];
            default: return ARCOIRIS[siguienteColor++ % ARCOIRIS.length];
        }
    }

    // ---------- construcción ----------
    private void construir() {
        teclas.clear();
        boolean redonda = est.forma == Estilo.FORMA_REDONDA;
        Tecla tb = new Tecla(); tb.tipo = T_BARRA; tb.circulo = redonda; teclas.add(tb);
        if (barraAbierta) {
            for (String id : herramientas) {
                Tecla t = new Tecla(); t.tipo = T_TOOL; t.tool = id; t.label = Datos.nombreHerramienta(id); t.circulo = false; teclas.add(t);
            }
            sugs[0] = sugs[1] = sugs[2] = null;
        } else {
            for (int i = 0; i < 3; i++) {
                Tecla t = new Tecla(); t.tipo = T_SUG; t.sug = i; t.circulo = false; sugs[i] = t; teclas.add(t);
            }
            Tecla mic = new Tecla(); mic.tipo = T_MIC; mic.label = "mic"; mic.circulo = redonda; teclas.add(mic);
        }
        String[][] base = MODO_123.equals(modo) ? NUM : MODO_SYM.equals(modo) ? SYM : MODO_EMOJI.equals(modo) ? EMOJI : ABC;
        List<String[]> filas = new ArrayList<>();
        boolean conAccesos = est.filaAccesos && !accesos.isEmpty() && !MODO_EMOJI.equals(modo);
        if (conAccesos) filas.add(new String[]{"@ACCESOS"});
        if (base == ABC && emojiFilaOn()) filas.add(FILA_EMOJI);
        if (base == ABC && est.filaNumeros) filas.add(FILA_NUM);
        for (String[] f : base) filas.add(f);
        filasAct = filas.toArray(new String[0][]);
        int ultima = filasAct.length - 1;
        boolean emoji = MODO_EMOJI.equals(modo);
        for (int f = 0; f < filasAct.length; f++) {
            if (filasAct[f].length == 1 && "@ACCESOS".equals(filasAct[f][0])) {
                for (String[] a : accesos) {
                    Tecla t = new Tecla(); t.tipo = T_ATAJO; t.label = a[0]; t.texto = a[1]; t.accion = a[2];
                    t.circulo = false; t.oscura = true; t.fila = f; t.cols = Math.max(1f, Math.min(2.5f, a[0].length() * .45f + .6f));
                    teclas.add(t);
                }
                continue;
            }
            for (String k : filasAct[f]) {
                Tecla t = new Tecla();
                t.label = k; t.texto = k; t.fila = f;
                t.circulo = redonda;
                if (filasAct[f] == FILA_EMOJI) {
                    t.circulo = false;
                    if (k.equals("⌄")) { t.tipo = T_CHEV; t.label = ""; t.oscura = true; }
                    else t.tipo = T_CHAR;
                }
                else if (k.equals("⇧")) { t.tipo = T_SHIFT; t.cols = 1.5f; t.circulo = false; t.oscura = true; }
                else if (k.equals("⌫")) { t.tipo = T_DEL; t.cols = 1.5f; t.oscura = true; }
                else if (k.equals(" ")) { t.tipo = T_SPACE; t.cols = emoji ? 5f : (base == ABC ? 4.6f : 4.5f); t.circulo = false; t.label = est.espacio; }
                else if (k.equals("⏎")) { t.tipo = T_RETURN; t.cols = base == ABC ? 1.7f : 2f; t.circulo = false; t.oscura = true; }
                else if (k.length() > 1 && k.startsWith("#")) {
                    t.tipo = T_MODO; t.modo = k.substring(1); t.circulo = false; t.oscura = true;
                    t.cols = emoji ? 1.5f : (k.equals("#emoji") ? 1.2f : 1.3f);
                    t.label = k.equals("#123") ? "123" : k.equals("#abc") ? "ABC" : k.equals("#sym") ? "#+=" : "🙂";
                    if (f == ultima - 1) t.cols = 1.5f;
                    else if (base == ABC) t.cols = k.equals("#emoji") ? 1.1f : 1.2f;
                }
                else if (f == ultima && (k.equals(".") || k.equals(","))) { t.tipo = T_PUNTO; t.cols = 1f; t.circulo = false; t.alt = k.equals(".") ? "?" : "¿"; }
                else {
                    t.tipo = T_CHAR;
                    switch (k) {
                        case "a": t.alt = "á"; break; case "e": t.alt = "é"; break; case "i": t.alt = "í"; break;
                        case "o": t.alt = "ó"; break; case "u": t.alt = "ú"; break; case "n": t.alt = "ñ"; break;
                        case "?": t.alt = "¿"; break; case "!": t.alt = "¡"; break; case "c": t.alt = "ç"; break;
                        case "-": t.alt = "—"; break; case ".": t.alt = "…"; break;
                        case "'": t.alt = "\""; break; case "$": t.alt = "COP "; break; case "#": t.alt = "№"; break;
                        case "1": t.alt = "!"; break; case "2": t.alt = "@"; break; case "3": t.alt = "#"; break;
                        case "4": t.alt = "$"; break; case "5": t.alt = "%"; break; case "6": t.alt = "&"; break;
                        case "7": t.alt = "/"; break; case "8": t.alt = "*"; break; case "9": t.alt = "("; break;
                        case "0": t.alt = ")"; break;
                    }
                    if (base == ABC && filasAct[f] != FILA_EMOJI && k.length() == 1 && Character.isLetter(k.charAt(0))) {
                        String ac = "";
                        switch (k) {
                            case "a": ac = "á à ä â"; break; case "e": ac = "é è ë ê"; break; case "i": ac = "í ì ï î"; break;
                            case "o": ac = "ó ò ö ô"; break; case "u": ac = "ú ü ù û"; break; case "n": ac = "ñ"; break;
                            case "c": ac = "ç"; break; case "y": ac = "ý ÿ"; break;
                        }
                        String dg = filasAct[f] == ABC[0] && !est.filaNumeros ? String.valueOf("1234567890".charAt("qwertyuiop".indexOf(k))) : "";
                        String todo = (ac + " " + dg).trim();
                        if (!todo.isEmpty()) {
                            t.alts = todo.split(" "); t.alt = t.alts[0];
                            if (!dg.isEmpty() && est.skin > Skins.IOS) t.num = dg;
                        }
                    }
                }
                teclas.add(t);
            }
        }
        if (getWidth() > 0) { distribuir(getWidth()); }
    }

    private float altoSug() { return 40 * dp; }
    private float pad() { return 4 * dp; }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        float colW = (w - 2 * 4 * dp - 2 * pad()) / 10f;
        filaH = Math.max(46 * dp, Math.min(58 * dp, colW + 10 * dp)) * (est.altura / 100f);
        areaFilas = filaH * 4 + (emojiFilaOn() ? filaH * .72f : 0) + (est.filaNumeros ? filaH * .85f : 0) + (est.filaAccesos && !accesos.isEmpty() ? filaH * .8f : 0);
        float alto = 4 * dp + 8 * dp + altoSug() + 6 * dp + areaFilas + 8 * dp + navInset;
        setMeasuredDimension(w, (int) alto);
    }

    @Override protected void onSizeChanged(int w, int hh, int ow, int oh) { distribuir(w); }

    private void distribuir(int w) {
        float m = 4 * dp;
        panel.set(m, m, w - m, getMeasuredHeight() - m - navInset);
        panelPath.reset();
        panelPath.addRoundRect(panel, 22 * dp, 22 * dp, Path.Direction.CW);
        float x0 = panel.left + pad(), x1 = panel.right - pad();
        float y = panel.top + 8 * dp;
        float hs = altoSug(), gap = 5 * dp;
        // botón de la barra + sugerencias o herramientas
        float x = x0;
        float tx = 0;
        for (Tecla t : teclas) {
            if (t.tipo == T_BARRA) { t.forma.set(x, y, x + hs, y + hs); t.celda.set(panel.left, y - 6 * dp, x + hs + gap / 2, y + hs + 5 * dp); x += hs + gap; }
        }
        if (barraAbierta) {
            zonaTools.set(x, y - 6 * dp, panel.right, y + hs + 5 * dp);
            pTexto.setTextSize(14f * dp * (est.simbolos / 100f));
            tx = x;
            for (Tecla t : teclas) if (t.tipo == T_TOOL) {
                float tw = pTexto.measureText(t.label) + 28 * dp;
                t.forma.set(tx, y, tx + tw, y + hs);
                tx += tw + gap;
            }
            barScrollMax = Math.max(0, tx - gap - x1);
            barScroll = Math.max(0, Math.min(barScroll, barScrollMax));
        } else {
            float micW = hs;
            float sw = (x1 - x - micW - 3 * gap) / 3f;
            for (Tecla t : teclas) {
                if (t.tipo == T_SUG) { t.celda.set(x - gap / 2, y - 6 * dp, x + sw + gap / 2, y + hs + 5 * dp); t.forma.set(x, y, x + sw, y + hs); x += sw + gap; }
                else if (t.tipo == T_MIC) { t.celda.set(x - gap / 2, y - 6 * dp, panel.right, y + hs + 5 * dp); t.forma.set(x, y, x + micW, y + hs); }
            }
        }
        y += hs + 6 * dp;
        // filas: la fila de accesos y la de números son un poco más bajas
        int nf = filasAct.length;
        float[] altos = new float[nf];
        float total = 0;
        for (int f = 0; f < nf; f++) {
            boolean acc = filasAct[f].length == 1 && "@ACCESOS".equals(filasAct[f][0]);
            boolean num = filasAct[f] == FILA_NUM;
            altos[f] = acc ? .8f : num ? .85f : filasAct[f] == FILA_EMOJI ? .72f : 1f;
            total += altos[f];
        }
        float sep = est.separacion * dp * .5f + 1f * dp;
        float anch = Math.max(.6f, Math.min(1f, est.anchura / 100f));
        float yTop = y;
        for (int f = 0; f < nf; f++) {
            float rowH = areaFilas * altos[f] / total;
            List<Tecla> fila = new ArrayList<>();
            for (Tecla t : teclas) if (t.tipo != T_SUG && t.tipo != T_MIC && t.tipo != T_BARRA && t.tipo != T_TOOL && t.fila == f) fila.add(t);
            float cols = 0;
            for (Tecla t : fila) cols += t.cols;
            float base = (MODO_EMOJI.equals(modo) || filasAct[f] == FILA_EMOJI) && filasAct[f].length == 8 ? 8 : 10;
            float colW = (x1 - x0) / Math.max(base, cols);
            float tot = colW * cols;
            float cx = x0 + (x1 - x0 - tot) / 2f;
            for (int i = 0; i < fila.size(); i++) {
                Tecla t = fila.get(i);
                float cw = colW * t.cols;
                float left = (i == 0) ? panel.left : cx, right = (i == fila.size() - 1) ? panel.right : cx + cw;
                t.celda.set(left, yTop, right, yTop + rowH);
                float ccx = cx + cw / 2f, ccy = yTop + rowH / 2f;
                if (t.circulo) {
                    float d = Math.min(cw * anch - 2 * sep, rowH - 2 * sep - 2 * dp);
                    t.forma.set(ccx - d / 2, ccy - d / 2, ccx + d / 2, ccy + d / 2);
                } else {
                    float wv = (t.cols <= 1 ? cw * anch : cw) - 2 * sep;
                    t.forma.set(ccx - wv / 2, yTop + sep + 1 * dp, ccx + wv / 2, yTop + rowH - sep - 1 * dp);
                }
                cx += cw;
            }
            yTop += rowH;
        }
        for (Tecla t : teclas) {
            float hh = t.forma.height() / 2f;
            if (t.circulo) t.r = hh;
            else if (t.tipo == T_SUG || t.tipo == T_TOOL || t.tipo == T_MIC || t.tipo == T_BARRA) t.r = est.forma == Estilo.FORMA_REDONDA ? hh : hh * Math.max(.2f, est.radio / 100f);
            else t.r = est.forma == Estilo.FORMA_REDONDA ? hh : hh * (est.radio / 100f);
            t.clip.reset();
            t.clip.addRoundRect(t.forma, t.r, t.r, Path.Direction.CW);
        }
    }

    private boolean emojiFilaOn() { return est.skin == Skins.IOS && MODO_ABC.equals(modo) && prefs.getBoolean("emojiFila", true); }

    private void calcPopup() {
        if (pKey == null || pAlts == null) return;
        RectF f = pKey.forma;
        pCW = Math.max(f.width() * 1.05f, 40 * dp);
        pH = f.height() * 1.15f;
        float w = pCW * pAlts.length;
        pL = Math.max(panel.left + 3 * dp, Math.min(panel.right - 3 * dp - w, f.centerX() - w / 2f));
        pT = Math.max(panel.top + 3 * dp, f.top - pH - 6 * dp);
    }

    private int opaco(int c) { return Color.rgb(Color.red(c), Color.green(c), Color.blue(c)); }

    private void dibujarPopupYVista(Canvas c, long now) {
        // vista previa de la tecla pulsada
        if (vistaPrevia && !pOn && !gActivo && MODO_ABC.equals(modo)) {
            for (Tecla t : teclas) {
                if (!t.apretada || t.tipo != T_CHAR || t.label.length() != 1 || !Character.isLetter(t.label.charAt(0)) || filasAct[t.fila] == FILA_EMOJI) continue;
                RectF f = t.forma;
                float e = Math.min(1f, (now - t.pulsoT) / 90f);
                float k = .8f + .2f * (1f - (1f - e) * (1f - e));
                float w = Math.max(f.width() * 1.45f, 46 * dp) * k, h = f.height() * 1.2f * k;
                float cx = Math.max(panel.left + w / 2 + 2 * dp, Math.min(panel.right - w / 2 - 2 * dp, f.centerX()));
                float bot = f.top - 4 * dp, top = Math.max(panel.top + 2 * dp, bot - h);
                tmpR.set(cx - w / 2, top, cx + w / 2, top + h);
                dibujarBurbuja(c, tmpR, shift ? t.label.toUpperCase() : t.label, t, false, 30f);
                if (e < 1f) postInvalidateOnAnimation();
            }
        }
        if (pOn && pKey != null) {
            calcPopup();
            tmpR.set(pL, pT, pL + pCW * pAlts.length, pT + pH);
            pFill.setColor(Color.argb(70, 0, 0, 0)); c.drawRoundRect(tmpR.left, tmpR.top + 3 * dp, tmpR.right, tmpR.bottom + 3 * dp, 16 * dp, 16 * dp, pFill);
            for (int k = 0; k < pAlts.length; k++) {
                RectF r = new RectF(pL + pCW * k, pT, pL + pCW * (k + 1), pT + pH);
                dibujarBurbuja(c, r, shift ? pAlts[k].toUpperCase() : pAlts[k], pKey, k == pSel, 24f);
            }
        }
    }

    private void dibujarBurbuja(Canvas c, RectF r, String txt, Tecla t, boolean sel, float sp) {
        int fondo = Color.argb(244, Color.red(mezclar(opaco(col.fondoB), Color.WHITE, .26f)), Color.green(mezclar(opaco(col.fondoB), Color.WHITE, .26f)), Color.blue(mezclar(opaco(col.fondoB), Color.WHITE, .26f)));
        float fx = r.centerX() / Math.max(1, getWidth());
        int tc = col.texto;
        if (est.skin != 0) {
            Skins.Def sd = Skins.def(est.skin);
            int rel = Skins.relleno(est.skin, skinId(t), t.fila, fx);
            if (sd != null && sd.estilo != Skins.CRISTAL && rel != 0) fondo = Estilo.conAlfa(rel, 255);
            int ct = Skins.texto(est.skin, skinId(t), t.fila, fx);
            if (ct != 0) tc = ct;
        }
        if (sel) fondo = Estilo.conAlfa(col.color, 255);
        pFill.setColor(fondo); c.drawRoundRect(r, 14 * dp, 14 * dp, pFill);
        pFx.setStyle(Paint.Style.STROKE); pFx.setStrokeWidth(1.2f * dp); pFx.setColor(Color.argb(80, 255, 255, 255)); pFx.setAlpha(80);
        c.drawRoundRect(r, 14 * dp, 14 * dp, pFx);
        pFx.setStyle(Paint.Style.FILL); pFx.setColor(Color.BLACK); pFx.setAlpha(255);
        pTexto.clearShadowLayer();
        pTexto.setColor(sel ? Color.WHITE : tc);
        pTexto.setTextSize(sp * dp * (est.letra / 100f));
        texto(c, txt, r.centerX(), r.centerY());
    }

    private boolean deslizarCampo = true;
    void permitirDeslizar(boolean v) { deslizarCampo = v; }

    private void gAdd(float x, float y) { if (gn < gx.length) { gx[gn] = x; gy[gn] = y; gn++; } }

    /** Centro de cada letra del teclado (para reconocer la palabra deslizada). */
    HashMap<Character, float[]> centros() {
        HashMap<Character, float[]> m = new HashMap<>();
        for (Tecla t : teclas) if (t.tipo == T_CHAR && t.label.length() == 1 && Character.isLetter(t.label.charAt(0)) && filasAct[t.fila] != FILA_EMOJI)
            m.put(Character.toLowerCase(t.label.charAt(0)), new float[]{t.forma.centerX(), t.forma.centerY()});
        return m;
    }

    private RectF formaVisible(Tecla t) {
        if (t.tipo != T_TOOL) return t.forma;
        tmpR.set(t.forma); tmpR.offset(-barScroll, 0); return tmpR;
    }

    private Tecla buscar(float x, float y) {
        if (barraAbierta && zonaTools.contains(x, y)) {
            for (Tecla t : teclas) if (t.tipo == T_TOOL) { RectF f = formaVisible(t); if (x >= f.left - 3 * dp && x <= f.right + 3 * dp) return t; }
            return null;
        }
        for (Tecla t : teclas) if (t.tipo != T_TOOL && t.celda.contains(x, y)) return t;
        Tecla mejor = null; float d = Float.MAX_VALUE;
        for (Tecla t : teclas) {
            if (t.tipo == T_TOOL) continue;
            float dx = t.forma.centerX() - x, dy = t.forma.centerY() - y, dd = dx * dx + dy * dy;
            if (dd < d) { d = dd; mejor = t; }
        }
        return mejor;
    }

    private int tipoRespuesta(Tecla t) {
        switch (t.tipo) {
            case T_CHAR: case T_PUNTO: case T_SUG: return Respuesta.TIPO_LETRA;
            case T_DEL: return Respuesta.TIPO_BORRAR;
            case T_RETURN: return Respuesta.TIPO_ENVIAR;
            case T_SPACE: return Respuesta.TIPO_ESPACIO;
            default: return Respuesta.TIPO_ESPECIAL;
        }
    }

    // ---------- toques ----------
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        switch (a) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                ViewParent vp = getParent();
                if (vp != null) vp.requestDisallowInterceptTouchEvent(true);
                int i = e.getActionIndex(), id = e.getPointerId(i);
                float x = e.getX(i), y = e.getY(i);
                if (!panel.contains(x, y)) return true;
                Tecla t = buscar(x, y);
                final Toque q = new Toque(); q.t = t; q.x0 = x; q.y0 = y; q.scroll0 = barScroll;
                if (t == null) { if (barraAbierta && zonaTools.contains(x, y)) { q.arrastre = true; q.hecho = true; toques.put(id, q); } return true; }
                vaciarPendientes();
                if (t.tipo != T_TOOL) encender(t, x, y);
                else { t.apretada = true; t.pulsoT = SystemClock.uptimeMillis(); invalidate(); }
                toques.put(id, q);
                respuesta.tocar(est, prefs, tipoRespuesta(t));
                if (t.tipo == T_DEL) {
                    listener.onTecla(t); q.hecho = true;
                    q.largo = new Runnable() { @Override public void run() { listener.onTecla(q.t); encender(q.t, q.t.forma.centerX(), q.t.forma.centerY()); h.postDelayed(this, 55); } };
                    h.postDelayed(q.largo, 420);
                } else if (t.tipo == T_SHIFT || (t.tipo == T_MODO && !"123".equals(t.modo))) {
                    listener.onTecla(t); q.hecho = true;
                } else if (t.tipo == T_BARRA) {
                    barraAbierta = !barraAbierta; barScroll = 0;
                    prefs.edit().putBoolean("barraAbierta", barraAbierta).apply();
                    construir(); q.hecho = true; invalidate();
                } else if (t.alt != null || t.tipo == T_SPACE || t.tipo == T_MODO) {
                    q.largo = () -> {
                        if (q.hecho) return;
                        q.hecho = true;
                        if (q.t.tipo == T_CHAR && q.t.alts != null && q.t.alts.length > 1) {
                            q.popup = true; pOn = true; pKey = q.t; pAlts = q.t.alts; pSel = 0;
                            respuesta.tocar(est, prefs, Respuesta.TIPO_ESPECIAL); invalidate();
                        } else { listener.onTeclaLarga(q.t); respuesta.tocar(est, prefs, Respuesta.TIPO_ESPECIAL); }
                    };
                    h.postDelayed(q.largo, 380);
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    Toque q = toques.get(e.getPointerId(i));
                    if (q == null) continue;
                    float dx = e.getX(i) - q.x0;
                    // desplazar la barra de herramientas
                    if (barraAbierta && (q.arrastre || (q.t != null && q.t.tipo == T_TOOL))) {
                        if (Math.abs(dx) > 8 * dp) { q.arrastre = true; q.hecho = true; if (q.t != null) q.t.apretada = false; }
                        if (q.arrastre) { barScroll = Math.max(0, Math.min(barScrollMax, q.scroll0 - dx)); invalidate(); }
                        continue;
                    }
                    if (q.t == null) continue;
                    if (q.popup) {
                        calcPopup();
                        int sel = (int) Math.floor((e.getX(i) - pL) / pCW);
                        sel = Math.max(0, Math.min(pAlts.length - 1, sel));
                        if (sel != pSel) { pSel = sel; respuesta.tocar(est, prefs, Respuesta.TIPO_ESPECIAL); invalidate(); }
                        continue;
                    }
                    if (deslizar && deslizarCampo && q.t.tipo == T_CHAR && MODO_ABC.equals(modo) && q.t.label.length() == 1 && Character.isLetter(q.t.label.charAt(0)) && filasAct[q.t.fila] != FILA_EMOJI) {
                        if (!q.glide && !q.hecho && toques.size() == 1) {
                            float ddx = e.getX(i) - q.x0, ddy = e.getY(i) - q.y0;
                            Tecla ahora = buscar(e.getX(i), e.getY(i));
                            if (ahora != q.t && ahora != null && ahora.tipo == T_CHAR && ddx * ddx + ddy * ddy > (24 * dp) * (24 * dp)) {
                                q.glide = true; q.hecho = true;
                                if (q.largo != null) h.removeCallbacks(q.largo);
                                gn = 0; gAdd(q.x0, q.y0); gActivo = true; gFin = -1;
                            }
                        }
                        if (q.glide) {
                            for (int hi = 0; hi < e.getHistorySize(); hi++) gAdd(e.getHistoricalX(i, hi), e.getHistoricalY(i, hi));
                            gAdd(e.getX(i), e.getY(i));
                            invalidate();
                            continue;
                        }
                    }
                    // deslizar en la barra de sugerencias: izquierda deshace, derecha rehace
                    if (q.t.tipo == T_SUG && gestoBarra && !q.hecho && Math.abs(dx) > 60 * dp) {
                        q.hecho = true; listener.onGestoBarra(dx < 0 ? -1 : 1);
                        respuesta.tocar(est, prefs, Respuesta.TIPO_ESPECIAL);
                        continue;
                    }
                    // deslizar en espacio: mueve el cursor
                    if (q.t.tipo == T_SPACE && gestoCursor) {
                        int pasos = (int) (dx / (14 * dp));
                        if (pasos != q.pasos) {
                            if (q.largo != null) h.removeCallbacks(q.largo);
                            listener.onCursor(pasos - q.pasos); q.pasos = pasos; q.hecho = true;
                        }
                    }
                    // deslizar a la izquierda desde borrar: borra palabras
                    if (q.t.tipo == T_DEL && gestoBorrar) {
                        int pasos = (int) (-dx / (26 * dp));
                        if (pasos > q.pasos) {
                            if (q.largo != null) h.removeCallbacks(q.largo);
                            for (int k = q.pasos; k < pasos; k++) { listener.onBorrarPalabra(); encender(q.t, q.t.forma.centerX(), q.t.forma.centerY()); }
                            q.pasos = pasos;
                        }
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int id = e.getPointerId(e.getActionIndex());
                Toque q = toques.get(id);
                toques.remove(id);
                if (q != null) {
                    if (q.largo != null) h.removeCallbacks(q.largo);
                    if (q.t != null) { q.t.apretada = false; q.t.sueltaT = SystemClock.uptimeMillis(); }
                    if (q.popup) {
                        Tecla r = new Tecla(); r.tipo = T_CHAR; r.label = q.t.label; r.texto = q.t.texto; r.fila = q.t.fila; r.alt = pAlts[Math.max(0, Math.min(pAlts.length - 1, pSel))];
                        pOn = false; listener.onTeclaLarga(r);
                    }
                    else if (q.glide) { gActivo = false; gFin = SystemClock.uptimeMillis(); listener.onDeslizar(gx, gy, gn); }
                    else if (!q.hecho) disparar(q);
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                for (int i = 0; i < toques.size(); i++) { Toque q = toques.valueAt(i); if (q.largo != null) h.removeCallbacks(q.largo); if (q.t != null) { q.t.apretada = false; q.t.sueltaT = SystemClock.uptimeMillis(); } }
                toques.clear();
                gActivo = false; gn = 0; pOn = false;
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void vaciarPendientes() {
        for (int i = 0; i < toques.size(); i++) {
            Toque q = toques.valueAt(i);
            if (!q.hecho && q.t != null) { if (q.largo != null) h.removeCallbacks(q.largo); disparar(q); }
        }
    }

    private void disparar(Toque q) {
        q.hecho = true;
        if (q.t.tipo == T_SUG) listener.onSugerencia(q.t.sug);
        else if (q.t.tipo == T_CHEV) { prefs.edit().putBoolean("emojiFila", false).apply(); construir(); requestLayout(); invalidate(); }
        else if (q.t.tipo == T_TOOL) listener.onHerramienta(q.t.tool);
        else listener.onTecla(q.t);
    }

    private void encender(Tecla t, float x, float y) {
        long now = SystemClock.uptimeMillis();
        int c = colorToque();
        t.glow = 1f; t.luz = c; t.rippleT = now; t.pulsoT = now; t.apretada = true; t.rx = x; t.ry2 = y;
        if (est.onda) {
            Onda o = new Onda(); o.x = x; o.y = y; o.t = now; o.color = c; ondas.add(o);
            if (ondas.size() > 8) ondas.remove(0);
        }
        if (est.pulso) {
            Anillo a = new Anillo(); a.x = t.forma.centerX(); a.y = t.forma.centerY(); a.r0 = Math.min(t.forma.width(), t.forma.height()) * .45f;
            a.r1 = a.r0 + 26 * dp * (est.intensidad / 100f); a.t = now; a.color = c; a.grosor = 2.2f * dp; anillos.add(a);
        }
        if (est.gota) {
            for (int k = 0; k < 2; k++) {
                Anillo a = new Anillo(); a.x = x; a.y = y; a.r0 = 2 * dp; a.r1 = (22 + k * 12) * dp * (est.intensidad / 100f);
                a.t = now + k * 110; a.color = c; a.grosor = 1.4f * dp; anillos.add(a);
            }
        }
        while (anillos.size() > 16) anillos.remove(0);
        if (est.estrellas) lanzar(x, y, 1, 5, c, now);
        if (est.corazones) lanzar(x, y, 2, 3, c, now);
        if (est.confeti) lanzar(x, y, 3, 8, c, now);
        if (est.chispas) {
            int n = 9;
            for (int i = 0; i < n; i++) {
                Chispa ch = new Chispa();
                double ang = (Math.PI * 2 * i / n) + rnd.nextFloat() * .5f;
                float v = (0.07f + rnd.nextFloat() * 0.11f) * dp * (est.intensidad / 100f);
                ch.x = x; ch.y = y; ch.vx = (float) Math.cos(ang) * v; ch.vy = (float) Math.sin(ang) * v - 0.03f * dp;
                ch.r = (1.4f + rnd.nextFloat() * 1.6f) * dp; ch.t = now;
                int[] pa = paleta(); ch.color = pa != null ? pa[rnd.nextInt(pa.length)] : c;
                chispas.add(ch);
            }
            while (chispas.size() > 72) chispas.remove(0);
        }
        invalidate();
    }

    /** Lanza partículas con forma (estrella, corazón, confeti) que suben y se desvanecen. */
    private void lanzar(float x, float y, int forma, int n, int color, long now) {
        for (int i = 0; i < n; i++) {
            Chispa ch = new Chispa();
            double ang = -Math.PI / 2 + (rnd.nextFloat() - .5f) * 2.2f;
            float v = (0.05f + rnd.nextFloat() * 0.09f) * dp * (est.intensidad / 100f);
            ch.x = x + (rnd.nextFloat() - .5f) * 10 * dp; ch.y = y; ch.vx = (float) Math.cos(ang) * v; ch.vy = (float) Math.sin(ang) * v;
            ch.r = (forma == 3 ? 2.6f : 4.2f + rnd.nextFloat() * 2f) * dp; ch.t = now; ch.forma = forma; ch.rot = rnd.nextFloat() * 6.28f;
            ch.g = forma == 3 ? 0.00016f * dp : 0.00003f * dp;
            ch.color = forma == 2 ? Color.rgb(255, 111, 181) : (paleta() != null ? paleta()[rnd.nextInt(paleta().length)] : color);
            chispas.add(ch);
        }
        while (chispas.size() > 80) chispas.remove(0);
    }

    private void forma(Canvas c, Chispa ch, float px, float py, float r) {
        switch (ch.forma) {
            case 1: // estrella de 4 puntas
                tmp.reset();
                tmp.moveTo(px, py - r); tmp.quadTo(px, py, px + r, py); tmp.quadTo(px, py, px, py + r);
                tmp.quadTo(px, py, px - r, py); tmp.quadTo(px, py, px, py - r); tmp.close();
                c.drawPath(tmp, pFx); break;
            case 2: // corazón
                tmp.reset();
                tmp.moveTo(px, py + r * .9f);
                tmp.cubicTo(px - r * 1.5f, py - r * .1f, px - r * .6f, py - r * 1.2f, px, py - r * .35f);
                tmp.cubicTo(px + r * .6f, py - r * 1.2f, px + r * 1.5f, py - r * .1f, px, py + r * .9f);
                c.drawPath(tmp, pFx); break;
            case 3: // confeti
                c.save(); c.rotate((float) Math.toDegrees(ch.rot), px, py);
                c.drawRect(px - r, py - r * .5f, px + r, py + r * .5f, pFx);
                c.restore(); break;
            default: c.drawCircle(px, py, r, pFx);
        }
    }

    // ---------- dibujo ----------
    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = ultimoFrame == 0 ? 16 : Math.min(64, now - ultimoFrame);
        ultimoFrame = now;
        boolean animando = false;

        // fondo (alfa a 255 antes de usar degradados: si no, hereda el de la última tecla)
        pFill.setColor(Color.BLACK);
        if (shPanel == null || shPanelA != col.fondoA || shPanelB != col.fondoB || shPanelT != panel.top || shPanelH != panel.bottom) {
            shPanel = new LinearGradient(0, panel.top, 0, panel.bottom, col.fondoA, col.fondoB, Shader.TileMode.CLAMP);
            shPanelA = col.fondoA; shPanelB = col.fondoB; shPanelT = panel.top; shPanelH = panel.bottom;
            shVelo = col.velo ? new LinearGradient(0, panel.top, 0, panel.bottom, Color.argb(30, 255, 255, 255), Color.argb(10, 255, 255, 255), Shader.TileMode.CLAMP) : null;
        }
        pFill.setShader(shPanel);
        c.drawPath(panelPath, pFill);
        if (col.velo && shVelo != null) { pFill.setShader(shVelo); c.drawPath(panelPath, pFill); }
        if (col.grano && shGrano != null) { pFill.setShader(shGrano); c.drawPath(panelPath, pFill); }
        pFill.setShader(null);
        if (Color.alpha(col.borde) > 0) { pBorde.setColor(Estilo.conAlfa(col.borde, Color.alpha(col.borde) / 2)); c.drawPath(panelPath, pBorde); }
        pFx.setColor(Color.BLACK);

        c.save();
        c.clipPath(panelPath);

        float dur = Math.max(.3f, est.duracion / 100f), inten = est.intensidad / 100f;
        float vel = 0.16f * dp * inten, vida = 480f * dur;
        Iterator<Onda> it = ondas.iterator();
        while (it.hasNext()) {
            Onda o = it.next();
            float edad = now - o.t;
            if (edad >= vida) { it.remove(); continue; }
            animando = true;
            float rad = edad * vel / dur, al = 1 - edad / vida;
            pFx.setStyle(Paint.Style.STROKE);
            pFx.setColor(o.color); pFx.setStrokeWidth(10 * dp); pFx.setAlpha((int) (70 * al));
            c.drawCircle(o.x, o.y, rad + 2 * dp, pFx);
            pFx.setColor(Color.WHITE); pFx.setStrokeWidth(2.2f * dp); pFx.setAlpha((int) (110 * al));
            c.drawCircle(o.x, o.y, rad + 6 * dp, pFx);
            pFx.setStyle(Paint.Style.FILL); pFx.setColor(Color.BLACK); pFx.setAlpha(255);
        }

        float caida = (float) Math.pow(0.88, dt / 16.67 / dur);
        for (Tecla t : teclas) {
            float v = t.glow * caida;
            if (t.apretada && t.tipo != T_TOOL) v = 1f;
            float cx = t.forma.centerX(), cy = t.forma.centerY();
            for (Onda o : ondas) {
                float edad = now - o.t, rad = edad * vel / dur;
                float d = (float) Math.hypot(cx - o.x, cy - o.y);
                float hit = Math.max(0, 1 - Math.abs(d - rad) / (18 * dp)) * (1 - edad / vida) * 0.3f;
                if (hit > v) { v = hit; t.luz = o.color; }
            }
            if (v < 0.01f) v = 0;
            t.glow = v;
            if (v > 0) animando = true;
            if (t.tipo == T_TOOL) {
                RectF f = formaVisible(t);
                if (f.right < panel.left || f.left > panel.right) continue;
            }
            if (dibujarTecla(c, t, v, now, dur)) animando = true;
        }

        // anillos (pulso y gotas)
        Iterator<Anillo> ia = anillos.iterator();
        pFx.setStyle(Paint.Style.STROKE);
        while (ia.hasNext()) {
            Anillo a = ia.next();
            float e = (now - a.t) / (520f * dur);
            if (e >= 1) { ia.remove(); continue; }
            animando = true;
            if (e < 0) continue;
            float k = 1 - (1 - e) * (1 - e);
            pFx.setColor(a.color); pFx.setAlpha((int) (200 * (1 - e)));
            pFx.setStrokeWidth(a.grosor * (1 - .5f * e));
            c.drawCircle(a.x, a.y, a.r0 + (a.r1 - a.r0) * k, pFx);
        }
        pFx.setStyle(Paint.Style.FILL); pFx.setColor(Color.BLACK); pFx.setAlpha(255);

        float vidaCh = 560f * dur;
        Iterator<Chispa> ic = chispas.iterator();
        while (ic.hasNext()) {
            Chispa ch = ic.next();
            float edad = now - ch.t;
            if (edad >= vidaCh) { ic.remove(); continue; }
            animando = true;
            float k = edad / dur;
            float gr = ch.forma == 0 ? 0.00012f * dp : ch.g;
            float px = ch.x + ch.vx * k, py = ch.y + ch.vy * k + gr * k * k;
            float al = 1 - edad / vidaCh;
            pFx.setColor(ch.color);
            pFx.setAlpha((int) (255 * al));
            forma(c, ch, px, py, ch.r * (0.6f + 0.4f * al));
        }
        pFx.setColor(Color.BLACK);

        if (barridoT >= 0 && col.velo) {
            float p = (now - barridoT) / 1600f;
            if (p >= 1) barridoT = -1;
            else {
                animando = true;
                float w = panel.width(), band = w * .35f;
                float x = -band + p * (w + 2 * band);
                pFx.setShader(new LinearGradient(x, 0, x + band, band * .45f,
                    new int[]{0, Color.argb(26, 255, 255, 255), Color.argb(46, 255, 255, 255), Color.argb(26, 255, 255, 255), 0},
                    new float[]{0, .4f, .5f, .6f, 1}, Shader.TileMode.CLAMP));
                c.drawRect(panel, pFx);
                pFx.setShader(null);
            }
        }
        dibujarPopupYVista(c, now);
        if (gn > 1 && (gActivo || now - gFin < 260)) {
            float al = gActivo ? 1f : 1f - (now - gFin) / 260f;
            gPath.reset(); gPath.moveTo(gx[0], gy[0]);
            for (int k = 1; k < gn; k++) gPath.lineTo(gx[k], gy[k]);
            pFx.setStyle(Paint.Style.STROKE); pFx.setStrokeCap(Paint.Cap.ROUND); pFx.setStrokeJoin(Paint.Join.ROUND);
            pFx.setColor(col.color); pFx.setStrokeWidth(8 * dp); pFx.setAlpha((int) (70 * al)); c.drawPath(gPath, pFx);
            pFx.setColor(Color.WHITE); pFx.setStrokeWidth(2.6f * dp); pFx.setAlpha((int) (230 * al)); c.drawPath(gPath, pFx);
            pFx.setStyle(Paint.Style.FILL); pFx.setStrokeCap(Paint.Cap.BUTT); pFx.setStrokeJoin(Paint.Join.MITER);
            pFx.setColor(Color.BLACK); pFx.setAlpha(255);
            animando = true;
        } else if (gn > 0 && !gActivo) gn = 0;
        c.restore();

        if (now - sugT < 300) animando = true;
        if (animando) postInvalidateOnAnimation(); else ultimoFrame = 0;
    }

    private static int mezclar(int a, int b, float t) {
        return Color.argb((int) (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t), (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
            (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t), (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /** @return true si la tecla sigue animándose */
    private boolean dibujarTecla(Canvas c, Tecla t, float v, long now, float dur) {
        boolean anim = false;
        RectF f = formaVisible(t);
        float cx = f.centerX(), cy = f.centerY(), rr = t.r, hh = f.height() / 2f;
        boolean on = (t.tipo == T_SHIFT && shift) || (t.tipo == T_BARRA && barraAbierta);
        boolean barra = t.tipo == T_SUG || t.tipo == T_TOOL || t.tipo == T_BARRA || t.tipo == T_MIC;
        boolean sinFondo = est.forma == Estilo.FORMA_SIN_FONDO && !barra;
        int luz = t.luz != 0 ? t.luz : col.color;
        Shader[] sh = shadersDe(luz);
        boolean ilumina = est.iluminar || t.tipo == T_SUG;

        // escala y rebote al presionar
        float esc = 1f;
        if (t.pulsoT >= 0) {
            float e = (now - t.pulsoT) / (260f * dur);
            if (est.escala && t.apretada) { esc = 1f - .09f * Math.min(1f, (now - t.pulsoT) / (60f * dur)); anim = true; }
            else if (est.rebote && e < 1) { esc = 1f + (float) (Math.sin(e * Math.PI) * .12f * (1 - e)); anim = true; }
            else if (est.escala && e < .4f) { esc = .9f + .1f * (e / .4f); anim = true; }
            else if (!t.apretada) t.pulsoT = -1;
            else anim = true;
        }
        if (est.escala && !t.apretada && t.sueltaT >= 0) {
            float er = (now - t.sueltaT) / (420f * dur);
            if (er < 1f) { esc = 1f - .09f * (float) (Math.exp(-5 * er) * Math.cos(10 * er)); anim = true; }
        }
        c.save();
        if (esc != 1f) c.scale(esc, esc, cx, cy);
        if (est.torcer && t.tipo != T_TOOL) {
            float amp = 0f;
            if (t.apretada && t.pulsoT >= 0) amp = Math.min(1f, (now - t.pulsoT) / (70f * dur));
            else if (t.sueltaT >= 0) {
                float e = (now - t.sueltaT) / (520f * dur);
                if (e < 1f) amp = (float) (Math.exp(-3.5 * e) * Math.cos(11 * e)); else t.sueltaT = -1;
            }
            if (amp != 0f) {
                anim = true;
                float dx = Math.max(-1f, Math.min(1f, (t.rx - cx) / Math.max(1f, f.width() / 2f)));
                float dy = Math.max(-1f, Math.min(1f, (t.ry2 - cy) / Math.max(1f, f.height() / 2f)));
                if (Math.abs(dx) < .25f) dx = dx < 0 ? -.25f : .25f; // siempre se tuerce un poco
                float k = est.intensidad / 100f;
                camara.save();
                camara.setLocation(0, 0, -6f);
                camara.rotateY(-dx * 24f * amp * k);
                camara.rotateX(dy * 20f * amp * k);
                camara.getMatrix(mat);
                camara.restore();
                mat.preTranslate(-cx, -cy); mat.postTranslate(cx, cy);
                c.concat(mat);
                c.rotate(dx * 6f * amp * k, cx, cy);
            }
        }

        if (v > 0 && ilumina && est.glow) {
            pFx.setShader(sh[0]); pFx.setAlpha((int) (110 * v * Math.min(1.5f, est.intensidad / 100f)));
            c.save(); c.translate(cx, cy); c.scale(f.width() / 2f + hh * .35f, hh * 1.3f); c.drawCircle(0, 0, 1, pFx); c.restore();
            pFx.setShader(null); pFx.setAlpha(255);
        }

        int base = barra ? col.barra : (t.oscura ? col.especial : col.tecla);
        if (on) base = Estilo.conAlfa(col.color, 140);
        Skins.Def sd = null; String kid = null; float fx = cx / Math.max(1, getWidth());
        if (est.skin != 0 && !barra && t.tipo != T_ATAJO && !MODO_EMOJI.equals(modo)) {
            kid = skinId(t);
            sd = Skins.def(est.skin);
            if (sd != null) { base = Skins.relleno(est.skin, kid, t.fila, fx); if (on) base = Estilo.conAlfa(col.color, 170); if (sd.ovalo) rr = hh; }
        }
        if (sd != null) {
            if (base != 0) {
                if (sd.estilo == Skins.KEYCAP) {
                    pFill.setColor(mezclar(base, Color.BLACK, .38f)); c.drawRoundRect(f, rr, rr, pFill);
                    tmpR.set(f.left, f.top, f.right, f.bottom - 3 * dp);
                    pFill.setColor(base); c.drawRoundRect(tmpR, rr, rr, pFill);
                    tmpR.set(f.left + f.width() * .12f, f.top + 2 * dp, f.right - f.width() * .12f, f.top + f.height() * .3f);
                    pFill.setColor(Color.argb(46, 255, 255, 255)); c.drawRoundRect(tmpR, tmpR.height() / 2f, tmpR.height() / 2f, pFill);
                } else {
                    pFill.setColor(base); c.drawRoundRect(f, rr, rr, pFill);
                    if (sd.estilo == Skins.CRISTAL) {
                        tmpR.set(f.left + 1.5f * dp, f.top + 1.5f * dp, f.right - 1.5f * dp, f.top + f.height() * .48f);
                        pFill.setColor(Color.argb(30, 255, 255, 255)); c.drawRoundRect(tmpR, rr * .9f, rr * .9f, pFill);
                    }
                }
            }
            int bd = sd.estilo == Skins.CRISTAL ? (base != 0 ? Color.argb(46, 255, 255, 255) : 0) : Skins.borde(est.skin, kid, t.fila, fx);
            if (bd != 0) {
                pFx.setStyle(Paint.Style.STROKE); pFx.setColor(bd);
                if (sd.brillaBorde || sd.estilo == Skins.CONTORNO) { pFx.setStrokeWidth(4 * dp); pFx.setAlpha(48); c.drawRoundRect(f, rr, rr, pFx); pFx.setColor(bd); }
                pFx.setStrokeWidth(1.3f * dp); pFx.setAlpha(255); c.drawRoundRect(f, rr, rr, pFx);
                pFx.setStyle(Paint.Style.FILL); pFx.setColor(Color.BLACK); pFx.setAlpha(255);
            }
        } else if (!sinFondo) { pFill.setColor(base); c.drawRoundRect(f, rr, rr, pFill); }
        if (v > 0 && ilumina) {
            int a = (int) (250 * Math.min(1f, v * 1.15f));
            if (sd != null && sd.estilo == Skins.CRISTAL) a = (int) (a * .42f);
            pFill.setColor(Estilo.conAlfa(luz, a));
            c.drawRoundRect(f, rr, rr, pFill);
            tmpR.set(f.left + f.width() * .14f, f.top + f.height() * .07f, f.right - f.width() * .14f, f.top + f.height() * .42f);
            pFill.setColor(Color.argb((int) (80 * v), 255, 255, 255));
            c.drawRoundRect(tmpR, tmpR.height() / 2f, tmpR.height() / 2f, pFill);
        }
        if (est.neon && v > 0 && !barra) {
            pFx.setStyle(Paint.Style.STROKE);
            pFx.setColor(luz);
            pFx.setStrokeWidth(5 * dp); pFx.setAlpha((int) (70 * v)); c.drawRoundRect(f, rr, rr, pFx);
            pFx.setStrokeWidth(1.8f * dp); pFx.setAlpha((int) (255 * Math.min(1f, v * 1.2f))); c.drawRoundRect(f, rr, rr, pFx);
            pFx.setStyle(Paint.Style.FILL); pFx.setColor(Color.BLACK); pFx.setAlpha(255);
        }
        if (est.destello && t.rippleT >= 0) {
            float e = (now - t.rippleT) / (600f * dur);
            if (e < 1) {
                anim = true;
                c.save();
                if (t.tipo == T_TOOL) { tmp.reset(); tmp.addRoundRect(f, rr, rr, Path.Direction.CW); c.clipPath(tmp); } else c.clipPath(t.clip);
                float k = 1 - (1 - e) * (1 - e);
                float rad = Math.max(f.width(), f.height()) * 0.8f * k * (est.intensidad / 100f);
                pFx.setShader(sh[1]); pFx.setAlpha((int) (170 * (1 - e)));
                c.save(); c.translate(t.rx, t.ry2); c.scale(Math.max(1, rad), Math.max(1, rad)); c.drawCircle(0, 0, 1, pFx); c.restore();
                pFx.setShader(null); pFx.setAlpha(255);
                c.restore();
            } else t.rippleT = -1;
        } else if (t.rippleT >= 0 && now - t.rippleT > 600 * dur) t.rippleT = -1;

        // contenido
        boolean encendida = (v > 0.35f && ilumina) || on;
        int colTexto = encendida ? Color.WHITE : (t.oscura || barra ? col.textoEsp : col.texto);
        if (sd != null && !encendida) { int ct = Skins.texto(est.skin, kid, t.fila, fx); if (ct != 0) colTexto = ct; }
        pTexto.setColor(colTexto); pIcono.setColor(colTexto);
        boolean claro = Color.red(colTexto) + Color.green(colTexto) + Color.blue(colTexto) > 382;
        int sombra = claro ? Color.argb(110, 0, 0, 0) : Color.argb(140, 255, 255, 255);
        float rs = (v > 0 && ilumina) ? 6 * dp * v + 1.5f * dp : 1.5f * dp;
        if (v > 0 && ilumina) sombra = Color.argb(160, 0, 0, 0);
        if (est.skin != 0 && !(v > 0 && ilumina)) { pTexto.clearShadowLayer(); pIcono.clearShadowLayer(); }
        else { pTexto.setShadowLayer(rs, 0, .5f * dp, sombra); pIcono.setShadowLayer(rs, 0, .5f * dp, sombra); }
        float L = est.letra / 100f, S = est.simbolos / 100f;
        switch (t.tipo) {
            case T_DEL: iconoBorrar(c, cx, cy, S); break;
            case T_SHIFT: iconoShift(c, cx, cy, S); break;
            case T_MIC: iconoMic(c, cx, cy, S); break;
            case T_BARRA: iconoBarra(c, cx, cy, S); break;
            case T_CHEV: {
                float w = 6 * dp;
                tmp.reset(); tmp.moveTo(cx - w, cy - w * .45f); tmp.lineTo(cx, cy + w * .45f); tmp.lineTo(cx + w, cy - w * .45f);
                c.drawPath(tmp, pIcono);
                break;
            }
            case T_SUG: {
                String s = textoSug[t.sug];
                if (s.isEmpty()) break;
                if (t.sug == 0 && literal) s = "“" + s + "”";
                pTexto.setTextSize(16f * dp * L);
                pTexto.setTypeface(t.sug == 0 && literal ? TF_ITA : t.sug == 1 ? TF_MED : TF_REG);
                float fade = Math.min(1f, (now - sugT) / 250f);
                pTexto.setAlpha((int) (255 * fade));
                s = recortar(s, f.width() - 14 * dp);
                texto(c, s, cx, cy + (1 - fade) * 6 * dp);
                pTexto.setAlpha(255);
                pTexto.setTypeface(TF_REG);
                break;
            }
            case T_TOOL:
                pTexto.setTextSize(14f * dp * S);
                texto(c, t.label, cx, cy);
                break;
            default: {
                String s = t.label;
                if (t.tipo == T_RETURN) s = retorno;
                float size;
                if (t.tipo == T_CHAR) {
                    boolean letra = MODO_ABC.equals(modo) && Character.isLetter(s.charAt(0));
                    if (shift && MODO_ABC.equals(modo)) s = s.toUpperCase();
                    if (MODO_EMOJI.equals(modo)) size = 24;
                    else if (filasAct[t.fila] == FILA_EMOJI) size = 21;
                    else if (letra) size = 22 * L;
                    else size = (filasAct[t.fila] == FILA_NUM ? 18 : 21) * S;
                } else if (t.tipo == T_ATAJO) size = 15f * S;
                else size = 15.5f * S;
                if (t.tipo == T_MODO && "🙂".equals(s)) size = 18;
                pTexto.setTextSize(size * dp);
                if (t.tipo == T_RETURN || t.tipo == T_SPACE || t.tipo == T_ATAJO) s = recortar(s, f.width() - 10 * dp);
                texto(c, s, cx, cy);
                if (t.num != null && est.skin > Skins.IOS && !encendida) {
                    pTexto.setTextSize(9f * dp * S); pTexto.setAlpha(170); pTexto.setShadowLayer(0, 0, 0, 0);
                    c.drawText(t.num, f.right - 8 * dp, f.top + 12 * dp, pTexto); pTexto.setAlpha(255);
                } else if (t.alt != null && !MODO_EMOJI.equals(modo) && !Character.isLetter(t.alt.charAt(0)) && t.alt.length() <= 2 && !encendida) {
                    pTexto.setTextSize(10f * dp * S);
                    pTexto.setAlpha(120);
                    pTexto.setShadowLayer(0, 0, 0, 0);
                    c.drawText(t.alt, f.right - (t.circulo ? f.width() * .2f : 9 * dp), f.top + (t.circulo ? f.height() * .3f : 13 * dp), pTexto);
                    pTexto.setAlpha(255);
                }
            }
        }
        c.restore();
        return anim;
    }

    /** Nombre de la tecla para las máscaras. */
    private String skinId(Tecla t) {
        switch (t.tipo) {
            case T_SHIFT: return "shift"; case T_DEL: return "del"; case T_SPACE: return "space"; case T_RETURN: return "enter";
            case T_MODO: return "#emoji".equals("#" + t.modo) || "emoji".equals(t.modo) ? "emoji" : "123";
            case T_PUNTO: return ",".equals(t.texto) ? "coma" : "punto";
        }
        String l = t.label == null ? "" : t.label.toLowerCase();
        return l.isEmpty() ? "?" : l;
    }

    private String recortar(String s, float max) {
        if (pTexto.measureText(s) <= max) return s;
        while (s.length() > 1 && pTexto.measureText(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    private void texto(Canvas c, String s, float cx, float cy) {
        Paint.FontMetrics fm = pTexto.getFontMetrics();
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, pTexto);
    }

    private void iconoBorrar(Canvas c, float cx, float cy, float k) {
        float s = dp * k;
        tmp.reset();
        tmp.moveTo(cx + 9 * s, cy - 7 * s); tmp.lineTo(cx - 3 * s, cy - 7 * s); tmp.lineTo(cx - 10 * s, cy);
        tmp.lineTo(cx - 3 * s, cy + 7 * s); tmp.lineTo(cx + 9 * s, cy + 7 * s); tmp.close();
        tmp.moveTo(cx, cy - 3 * s); tmp.lineTo(cx + 6 * s, cy + 3 * s);
        tmp.moveTo(cx + 6 * s, cy - 3 * s); tmp.lineTo(cx, cy + 3 * s);
        c.drawPath(tmp, pIcono);
    }

    private void iconoShift(Canvas c, float cx, float cy, float k) {
        float s = dp * k;
        tmp.reset();
        tmp.moveTo(cx, cy - 9 * s); tmp.lineTo(cx + 8 * s, cy); tmp.lineTo(cx + 4 * s, cy); tmp.lineTo(cx + 4 * s, cy + 6 * s);
        tmp.lineTo(cx - 4 * s, cy + 6 * s); tmp.lineTo(cx - 4 * s, cy); tmp.lineTo(cx - 8 * s, cy); tmp.close();
        if (shift) pIcono.setStyle(Paint.Style.FILL_AND_STROKE);
        c.drawPath(tmp, pIcono);
        pIcono.setStyle(Paint.Style.STROKE);
        if (caps) c.drawLine(cx - 5 * s, cy + 10 * s, cx + 5 * s, cy + 10 * s, pIcono);
    }

    private void iconoMic(Canvas c, float cx, float cy, float k) {
        float s = dp * 0.85f * k;
        RectF r = new RectF(cx - 3.5f * s, cy - 10 * s, cx + 3.5f * s, cy + 2 * s);
        c.drawRoundRect(r, 3.5f * s, 3.5f * s, pIcono);
        r.set(cx - 7 * s, cy - 6 * s, cx + 7 * s, cy + 6 * s);
        c.drawArc(r, 0, 180, false, pIcono);
        c.drawLine(cx, cy + 6 * s, cx, cy + 10 * s, pIcono);
    }

    /** Cuatro puntos (abrir barra) o una X suave (cerrar). */
    private void iconoBarra(Canvas c, float cx, float cy, float k) {
        float s = dp * k;
        if (barraAbierta) {
            c.drawLine(cx - 5 * s, cy - 5 * s, cx + 5 * s, cy + 5 * s, pIcono);
            c.drawLine(cx + 5 * s, cy - 5 * s, cx - 5 * s, cy + 5 * s, pIcono);
        } else {
            pIcono.setStyle(Paint.Style.FILL);
            float d = 4.5f * s, r = 2f * s;
            c.drawCircle(cx - d, cy - d, r, pIcono); c.drawCircle(cx + d, cy - d, r, pIcono);
            c.drawCircle(cx - d, cy + d, r, pIcono); c.drawCircle(cx + d, cy + d, r, pIcono);
            pIcono.setStyle(Paint.Style.STROKE);
        }
    }

    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); h.removeCallbacksAndMessages(null); }
}
