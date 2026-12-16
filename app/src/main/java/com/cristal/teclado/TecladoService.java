package com.cristal.teclado;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.BreakIterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TecladoService extends InputMethodService implements TecladoView.Listener {

    static final String PREFS = "teclado";

    private FrameLayout raiz;
    private TecladoView vista;
    private LinearLayout panel;
    private Predictor pred;
    private SharedPreferences prefs;
    private ClipboardManager clipboard;
    private boolean shift = true, caps = false;
    private long ultimoShift, ultimoEspacio;
    private boolean sinSugerencias, sinAprender, autoCorregir, predecir, campoClave, tecnico, numerico;
    private EditorInfo info;
    private boolean autoMayus = true, dobleEspacio = true;
    private String corrOriginal, corrNueva;
    private float dp;
    private boolean ventanaVisible;

    @Override public void onWindowHidden() { super.onWindowHidden(); ventanaVisible = false; }

    private final ClipboardManager.OnPrimaryClipChangedListener alCopiar = this::guardarCopiado;

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        pred = new Predictor(this, prefs);
        dp = getResources().getDisplayMetrics().density;
        clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) clipboard.addPrimaryClipChangedListener(alCopiar);
    }

    @Override public void onDestroy() {
        if (clipboard != null) clipboard.removePrimaryClipChangedListener(alCopiar);
        if (vista != null) vista.liberar();
        hiloPred.shutdownNow();
        super.onDestroy();
    }

    @Override public View onCreateInputView() {
        raiz = new FrameLayout(this);
        vista = new TecladoView(this, prefs, this);
        raiz.addView(vista, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ventanaTransparente();
        vista.post(this::desenfoque);
        return raiz;
    }

    private void ventanaTransparente() {
        try {
            Window w = getWindow().getWindow();
            if (w == null) return;
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setNavigationBarColor(Color.TRANSPARENT);
        } catch (Exception ignored) {}
    }

    /** Desenfoque real (Android 12+), solo si la ventana mide lo mismo que el teclado. */
    private void desenfoque() {
        if (android.os.Build.VERSION.SDK_INT < 31 || vista == null) return;
        try {
            Window w = getWindow().getWindow();
            if (w == null) return;
            android.view.WindowManager wm = (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
            View decor = w.getDecorView();
            if (wm == null || !wm.isCrossWindowBlurEnabled()) return;
            GradientDrawable fondo = new GradientDrawable();
            fondo.setColor(Color.argb(1, 0, 0, 0));
            fondo.setCornerRadii(new float[]{22 * dp, 22 * dp, 22 * dp, 22 * dp, 0, 0, 0, 0});
            w.setBackgroundDrawable(fondo);
            w.setBackgroundBlurRadius(prefs.getBoolean("desenfoque", true) ? (int) (34 * dp) : 0);
        } catch (Throwable ignored) {}
    }

    @Override public void onStartInputView(EditorInfo ei, boolean reiniciando) {
        super.onStartInputView(ei, reiniciando);
        info = ei;
        pred.cargar();
        pred.ajustarMemoria();
        if (vista == null) return;
        cerrarPanel();
        int clase = ei.inputType & InputType.TYPE_MASK_CLASS;
        int variacion = ei.inputType & InputType.TYPE_MASK_VARIATION;
        campoClave = clase == InputType.TYPE_CLASS_TEXT && (variacion == InputType.TYPE_TEXT_VARIATION_PASSWORD
            || variacion == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || variacion == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
            || (clase == InputType.TYPE_CLASS_NUMBER && variacion == InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        tecnico = clase == InputType.TYPE_CLASS_TEXT && (variacion == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            || variacion == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS || variacion == InputType.TYPE_TEXT_VARIATION_URI);
        numerico = clase == InputType.TYPE_CLASS_NUMBER || clase == InputType.TYPE_CLASS_PHONE || clase == InputType.TYPE_CLASS_DATETIME;
        predecir = prefs.getBoolean("predecir", true);
        autoCorregir = prefs.getBoolean("autocorregir", true) && !campoClave && !tecnico;
        sinSugerencias = campoClave || !predecir;
        sinAprender = campoClave || (ei.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
        autoMayus = prefs.getBoolean("autoMayus", true);
        dobleEspacio = prefs.getBoolean("dobleEspacio", true);
        vista.recargar();
        vista.permitirDeslizar(!campoClave && !tecnico);
        glideAlts = null;
        vista.setModo(clase == InputType.TYPE_CLASS_NUMBER || clase == InputType.TYPE_CLASS_PHONE || clase == InputType.TYPE_CLASS_DATETIME
            ? TecladoView.MODO_123 : TecladoView.MODO_ABC);
        vista.setRetorno(etiquetaRetorno(ei));
        caps = false;
        // la animación solo al aparecer el teclado; no al pasar a otro campo ni al dar "continuar"
        vista.entrada(!ventanaVisible && !reiniciando && prefs.getBoolean("animar", false));
        ventanaVisible = true;
        if (vista != null) { vista.post(this::desenfoque); vista.postDelayed(this::desenfoque, 350); }
        actualizar();
    }

    @Override public void onFinishInputView(boolean terminando) {
        super.onFinishInputView(terminando);
        if (vista != null) { vista.salida(); vista.soltarMemoria(); }
        glideAlts = null;
        if (pred != null) pred.guardarYa();
        cerrarPanel();
    }

    @Override public void onUpdateSelection(int os, int oe, int ns, int ne, int cs, int ce) {
        super.onUpdateSelection(os, oe, ns, ne, cs, ce);
        if (SystemClock.uptimeMillis() - ultAct < 120) return; // es el eco de lo que acabamos de escribir
        actualizar();
    }

    private String etiquetaRetorno(EditorInfo ei) {
        if (ei.actionLabel != null && ei.actionLabel.length() > 0) return ei.actionLabel.toString().toLowerCase(Locale.ROOT);
        if ((ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "continuar";
        switch (ei.imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_SEND: return "enviar";
            case EditorInfo.IME_ACTION_SEARCH: return "buscar";
            case EditorInfo.IME_ACTION_GO: return "ir";
            case EditorInfo.IME_ACTION_NEXT: return "siguiente";
            case EditorInfo.IME_ACTION_DONE: return "listo";
            default: return "continuar";
        }
    }

    private static boolean multilinea(EditorInfo ei) { return (ei.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0; }

    private String antes() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return "";
        CharSequence b = ic.getTextBeforeCursor(80, 0);
        return b == null ? "" : b.toString();
    }

    private String glidePalabra; private String[] glideAlts;
    private final java.util.concurrent.ExecutorService hiloPred = java.util.concurrent.Executors.newSingleThreadExecutor();
    private volatile int seqPred; private long ultAct;

    private static String capitalizar(String w) { return w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1); }

    @Override public void onDeslizar(float[] xs, float[] ys, int n) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || vista == null) return;
        corrOriginal = null; corrNueva = null;
        String b = antes();
        if (!Predictor.parcial(b).isEmpty()) { espacio(ic); b = antes(); }
        final String prev = Predictor.palabraAnterior(b, ""), prev2 = Predictor.palabraAntesDeAnterior(b, "");
        final boolean may = shift || caps || Predictor.inicioFrase(b);
        final java.util.HashMap<Character, float[]> cs = vista.centros();
        // copia de la ruta: la vista reutiliza sus arreglos en el siguiente deslizamiento
        final float[] px = java.util.Arrays.copyOf(xs, n), py = java.util.Arrays.copyOf(ys, n);
        final EditorInfo ei = info;
        ++seqPred; // las sugerencias pendientes ya no sirven
        // reconocer la palabra en el hilo de sugerencias: el dibujo no se traba al soltar el dedo (v2.9)
        hiloPred.execute(() -> {
            String[] r = null;
            try { r = pred.deslizar(cs, px, py, n, prev, prev2); } catch (Throwable ignorada) { }
            final String[] c = r;
            if (vista != null) vista.post(() -> {
                if (vista == null || info != ei) return;
                InputConnection ic2 = getCurrentInputConnection();
                if (ic2 == null) return;
                if (c == null) { actualizar(); return; }
                String[] alts = new String[3];
                for (int i = 0; i < 3; i++) alts[i] = c[i] == null ? "" : (may ? capitalizar(c[i]) : c[i]);
                ic2.commitText(alts[0] + " ", 1);
                if (!sinAprender) pred.aprender(prev2, prev, c[0]);
                if (!caps) shift = false;
                glidePalabra = alts[0];
                glideAlts = new String[]{alts[1], alts[0], alts[2]};
                actualizar();
            });
        });
    }

    private void actualizar() {
        if (vista == null) return;
        ultAct = SystemClock.uptimeMillis();
        InputConnection ic = getCurrentInputConnection();
        if (!caps) {
            boolean auto = false;
            if (autoMayus && ic != null && info != null && TecladoView.MODO_ABC.equals(vista.getModo())) auto = ic.getCursorCapsMode(info.inputType) != 0;
            shift = auto;
        }
        vista.setShift(shift || caps, caps);
        if (sinSugerencias || TecladoView.MODO_EMOJI.equals(vista.getModo())) { vista.setSugerencias(new String[]{"", "", ""}, false); return; }
        if (glideAlts != null) {
            if (antes().endsWith(glidePalabra + " ")) { vista.setSugerencias(glideAlts, false); return; }
            glideAlts = null;
        }
        final String txt = antes();
        final int seq = ++seqPred;
        hiloPred.execute(() -> {
            if (seq != seqPred) return; // ya se escribió otra letra: no calcular sugerencias viejas
            try {
                boolean[] lit = new boolean[1];
                final String[] r = pred.predecir(txt, lit);
                final boolean l0 = lit[0];
                if (vista != null) vista.post(() -> { if (seq == seqPred && vista != null) vista.setSugerencias(r, l0); });
            } catch (Throwable ignorada) { }
        });
    }

    // ================= teclas =================
    @Override public void onTecla(TecladoView.Tecla t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String orig = corrOriginal, nueva = corrNueva;
        corrOriginal = null; corrNueva = null;
        if (t.tipo == TecladoView.T_DEL && orig != null && deshacerCorreccion(ic, orig, nueva)) { actualizar(); return; }
        switch (t.tipo) {
            case TecladoView.T_CHAR: {
                String s = t.texto;
                if ((shift || caps) && TecladoView.MODO_ABC.equals(vista.getModo())) s = s.toUpperCase(Locale.ROOT);
                ic.commitText(s, 1);
                if (shift && !caps) shift = false;
                break;
            }
            case TecladoView.T_SHIFT: {
                long now = SystemClock.uptimeMillis();
                if (caps) { caps = false; shift = false; }
                else if (shift && now - ultimoShift < 350) caps = true;
                else shift = !shift;
                ultimoShift = now;
                vista.setShift(shift || caps, caps);
                return;
            }
            case TecladoView.T_DEL: borrar(ic); break;
            case TecladoView.T_SPACE: espacio(ic); break;
            case TecladoView.T_PUNTO: puntuacion(ic, t.texto); break;
            case TecladoView.T_RETURN: retorno(ic); break;
            case TecladoView.T_MODO: caps = false; vista.setModo(t.modo); break;
            case TecladoView.T_MIC: dictado(); return;
            case TecladoView.T_ATAJO:
                if (t.accion != null && !t.accion.isEmpty()) accion(t.accion);
                else ic.commitText(t.texto, 1);
                break;
        }
        actualizar();
    }

    @Override public void onTeclaLarga(TecladoView.Tecla t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (t.tipo == TecladoView.T_SPACE) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
            return;
        }
        if (t.tipo == TecladoView.T_MODO) { // mantener 123 abre los emojis
            if (prefs.getBoolean("gestoEmoji", true)) vista.setModo(TecladoView.MODO_EMOJI);
            else vista.setModo(t.modo);
            actualizar();
            return;
        }
        if (t.alt != null) {
            String s = t.alt;
            if ((shift || caps) && TecladoView.MODO_ABC.equals(vista.getModo())) s = s.toUpperCase(Locale.ROOT);
            ic.commitText(s, 1);
            if (shift && !caps) shift = false;
            actualizar();
        }
    }

    @Override public void onSugerencia(int i) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || sinSugerencias) return;
        corrOriginal = null; corrNueva = null;
        if (glideAlts != null && antes().endsWith(glidePalabra + " ")) {
            String alt = glideAlts[i];
            if (alt.isEmpty()) return;
            if (!alt.equals(glidePalabra)) {
                ic.beginBatchEdit(); ic.deleteSurroundingText(glidePalabra.length() + 1, 0); ic.commitText(alt + " ", 1); ic.endBatchEdit();
                if (!sinAprender) pred.aprender("", "", alt.toLowerCase(Locale.ROOT));
            }
            glideAlts = null; actualizar(); return;
        }
        // se escribe la palabra que se ve en la barra (antes se recalculaba aquí y podía salir otra)
        String b = antes();
        String w = vista.sugerencia(i);
        if (w.isEmpty()) return;
        String par = Predictor.parcial(b);
        String prev = Predictor.palabraAnterior(b, par);
        ic.beginBatchEdit();
        if (!par.isEmpty()) ic.deleteSurroundingText(par.length(), 0);
        ic.commitText(w + " ", 1);
        ic.endBatchEdit();
        if (!sinAprender) pred.aprender(Predictor.palabraAntesDeAnterior(b, par), prev, w);
        actualizar();
    }

    @Override public void onCursor(int pasos) {
        int code = pasos > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT;
        for (int i = 0; i < Math.abs(pasos); i++) sendDownUpKeyEvents(code);
    }

    /** Gesto: deslizar a la izquierda desde borrar borra la palabra anterior. */
    @Override public void onBorrarPalabra() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String b = antes();
        if (b.isEmpty()) return;
        int i = b.length();
        while (i > 0 && Character.isWhitespace(b.charAt(i - 1))) i--;
        while (i > 0 && !Character.isWhitespace(b.charAt(i - 1))) i--;
        ic.deleteSurroundingText(b.length() - i, 0);
        actualizar();
    }

    @Override public void onGestoBarra(int dir) { accion(dir < 0 ? "deshacer" : "rehacer"); }

    // ================= barra inteligente =================
    @Override public void onHerramienta(String id) {
        switch (id) {
            case "emoji": vista.setModo(TecladoView.MODO_EMOJI); vista.cerrarBarra(); prefs.edit().putBoolean("barraAbierta", false).apply(); actualizar(); break;
            case "clip": mostrarPortapapeles(); break;
            case "frases": mostrarFrases(); break;
            case "corregir": corregirTodo(); break;
            case "traducir": traducir(); break;
            case "temas": abrirAjustes("temas"); break;
            case "memoria": abrirAjustes("memoria"); break;
            case "ajustes": abrirAjustes(null); break;
            default: accion(id);
        }
    }

    /** Acciones de edición del campo de texto (las mismas del menú copiar/pegar de Android). */
    private void accion(String a) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        int id;
        switch (a) {
            case "pegar": id = android.R.id.paste; break;
            case "copiar": id = android.R.id.copy; break;
            case "cortar": id = android.R.id.cut; break;
            case "todo": id = android.R.id.selectAll; break;
            case "deshacer": id = android.R.id.undo; break;
            case "rehacer": id = android.R.id.redo; break;
            default: return;
        }
        boolean ok = ic.performContextMenuAction(id);
        if (!ok && (a.equals("deshacer") || a.equals("rehacer"))) {
            // respaldo: Ctrl+Z / Ctrl+Shift+Z
            int meta = KeyEvent.META_CTRL_ON | (a.equals("rehacer") ? KeyEvent.META_SHIFT_ON : 0);
            long now = SystemClock.uptimeMillis();
            ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, meta));
            ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, meta));
        }
        actualizar();
    }

    private void abrirAjustes(String seccion) {
        Intent i = new Intent(this, AjustesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (seccion != null) i.putExtra("seccion", seccion);
        startActivity(i);
        requestHideSelf(0);
    }

    /** Corrige todas las palabras escritas antes del cursor. */
    private void corregirTodo() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || campoClave) return;
        CharSequence cs = ic.getTextBeforeCursor(3000, 0);
        if (cs == null || cs.length() == 0) { Toast.makeText(this, "No hay texto para corregir", Toast.LENGTH_SHORT).show(); return; }
        String txt = cs.toString();
        Matcher m = Pattern.compile("[\\p{L}]+").matcher(txt);
        StringBuilder sb = new StringBuilder();
        int last = 0, n = 0;
        while (m.find()) {
            String w = m.group();
            String fix = pred.corregir(w);
            sb.append(txt, last, m.start());
            if (fix != null) { sb.append(fix); n++; } else sb.append(w);
            last = m.end();
        }
        sb.append(txt.substring(last));
        if (n == 0) { Toast.makeText(this, "Todo bien escrito ✓", Toast.LENGTH_SHORT).show(); return; }
        ic.beginBatchEdit();
        ic.deleteSurroundingText(txt.length(), 0);
        ic.commitText(sb.toString(), 1);
        ic.endBatchEdit();
        Toast.makeText(this, n == 1 ? "1 palabra corregida" : n + " palabras corregidas", Toast.LENGTH_SHORT).show();
        actualizar();
    }

    /** Traduce con Google Traductor (abre su ventana de traducción sobre la app). */
    private void traducir() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        String txt = sel != null && sel.length() > 0 ? sel.toString() : String.valueOf(ic.getTextBeforeCursor(2000, 0));
        if (txt.trim().isEmpty() || txt.equals("null")) { Toast.makeText(this, "Escribe o selecciona el texto que quieres traducir", Toast.LENGTH_SHORT).show(); return; }
        Intent i = new Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, txt).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
            .setPackage("com.google.android.apps.translate").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (i.resolveActivity(getPackageManager()) == null) { Toast.makeText(this, "Instala Google Traductor para usar esta herramienta", Toast.LENGTH_LONG).show(); return; }
        try { startActivity(i); } catch (Exception e) { Toast.makeText(this, "No se pudo abrir el traductor", Toast.LENGTH_SHORT).show(); }
    }

    // ================= portapapeles =================
    private void guardarCopiado() {
        if (!prefs.getBoolean("clipGuardar", true) || clipboard == null) return;
        try {
            ClipData cd = clipboard.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return;
            ClipDescription d = cd.getDescription();
            // no guardar lo que la app marcó como sensible (contraseñas, códigos)
            if (d != null && d.getExtras() != null && d.getExtras().getBoolean("android.content.extra.IS_SENSITIVE", false)) return;
            if (campoClave) return;
            CharSequence t = cd.getItemAt(0).coerceToText(this);
            if (t != null) Datos.agregarClip(prefs, t.toString());
        } catch (Exception ignored) {}
    }

    private void cerrarPanel() {
        if (panel != null && raiz != null) raiz.removeView(panel);
        panel = null;
    }

    /** Panel que tapa las filas de teclas, con el mismo estilo del teclado. */
    private LinearLayout nuevoPanel(String titulo, String accionTxt, Runnable accionExtra) {
        cerrarPanel();
        Estilo c = vista.colores();
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(Estilo.conAlfa(c.fondoB, Math.max(235, Color.alpha(c.fondoB))));
        fondo.setCornerRadius(18 * dp);
        p.setBackground(fondo);
        p.setPadding((int) (10 * dp), (int) (6 * dp), (int) (10 * dp), (int) (6 * dp));
        p.setClickable(true);

        LinearLayout cab = new LinearLayout(this);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        TextView tt = texto(titulo, 15, c.textoEsp, true);
        cab.addView(tt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (accionTxt != null) cab.addView(chip(accionTxt, c, v -> accionExtra.run()));
        TextView volver = chip("Teclado", c, v -> cerrarPanel());
        LinearLayout.LayoutParams lpv = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpv.leftMargin = (int) (6 * dp);
        cab.addView(volver, lpv);
        p.addView(cab, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (40 * dp)));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) vista.altoFilas());
        lp.topMargin = (int) vista.topFilas();
        lp.leftMargin = lp.rightMargin = (int) (8 * dp);
        raiz.addView(p, lp);
        panel = p;
        return p;
    }

    private void mostrarPortapapeles() {
        final LinearLayout p = nuevoPanel("Portapapeles", "Borrar", () -> {
            List<Datos.Clip> l = Datos.portapapeles(prefs);
            java.util.Iterator<Datos.Clip> it = l.iterator();
            while (it.hasNext()) if (!it.next().fijado) it.remove();
            Datos.guardarClips(prefs, l);
            mostrarPortapapeles();
        });
        Estilo c = vista.colores();
        ScrollView sv = new ScrollView(this);
        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        sv.addView(lista);
        p.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        final List<Datos.Clip> clips = Datos.portapapeles(prefs);
        if (!prefs.getBoolean("clipGuardar", true)) lista.addView(texto("El historial está apagado. Actívalo en Ajustes → Portapapeles.", 13, c.textoEsp, false));
        else if (clips.isEmpty()) lista.addView(texto("Copia algo y aparecerá aquí. Lo marcado como sensible (contraseñas) no se guarda." + (prefs.getBoolean("clipVence", true) ? " Lo que no fijes se borra a la hora." : ""), 13, c.textoEsp, false));
        for (final Datos.Clip clip : clips) {
            LinearLayout fila = new LinearLayout(this);
            fila.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable fd = new GradientDrawable();
            fd.setColor(c.tecla); fd.setCornerRadius(12 * dp);
            fila.setBackground(fd);
            fila.setPadding((int) (10 * dp), (int) (6 * dp), (int) (4 * dp), (int) (6 * dp));
            LinearLayout txt = new LinearLayout(this);
            txt.setOrientation(LinearLayout.VERTICAL);
            TextView cat = texto((clip.fijado ? "📌 " : "") + Datos.categoria(clip.texto), 11, c.texto, false);
            cat.setAlpha(.6f);
            TextView cuerpo = texto(clip.texto, 14, c.texto, false);
            cuerpo.setMaxLines(2); cuerpo.setEllipsize(TextUtils.TruncateAt.END);
            txt.addView(cat); txt.addView(cuerpo);
            txt.setOnClickListener(v -> { InputConnection ic = getCurrentInputConnection(); if (ic != null) ic.commitText(clip.texto, 1); cerrarPanel(); actualizar(); });
            fila.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            fila.addView(chip(clip.fijado ? "Soltar" : "Fijar", c, v -> {
                List<Datos.Clip> l = Datos.portapapeles(prefs);
                for (Datos.Clip x : l) if (x.texto.equals(clip.texto)) x.fijado = !x.fijado;
                Datos.guardarClips(prefs, l); mostrarPortapapeles();
            }));
            fila.addView(chip("✕", c, v -> {
                List<Datos.Clip> l = Datos.portapapeles(prefs);
                java.util.Iterator<Datos.Clip> it = l.iterator();
                while (it.hasNext()) if (it.next().texto.equals(clip.texto)) it.remove();
                Datos.guardarClips(prefs, l); mostrarPortapapeles();
            }));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (6 * dp);
            lista.addView(fila, lp);
        }
    }

    private void mostrarFrases() {
        final LinearLayout p = nuevoPanel("Frases", "Editar", () -> abrirAjustes("teclas"));
        Estilo c = vista.colores();
        ScrollView sv = new ScrollView(this);
        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        sv.addView(lista);
        p.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        for (final String f : Datos.frases(prefs)) {
            TextView t = texto(f, 15, c.texto, false);
            GradientDrawable fd = new GradientDrawable();
            fd.setColor(c.tecla); fd.setCornerRadius(12 * dp);
            t.setBackground(fd);
            t.setPadding((int) (12 * dp), (int) (10 * dp), (int) (12 * dp), (int) (10 * dp));
            t.setOnClickListener(v -> { InputConnection ic = getCurrentInputConnection(); if (ic != null) ic.commitText(f, 1); cerrarPanel(); actualizar(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (6 * dp);
            lista.addView(t, lp);
        }
    }

    private TextView texto(String s, int sp, int color, boolean negrita) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (negrita) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView chip(String s, Estilo c, View.OnClickListener l) {
        TextView t = texto(s, 13, c.textoEsp, true);
        GradientDrawable d = new GradientDrawable();
        d.setColor(c.barra); d.setCornerRadius(16 * dp);
        t.setBackground(d);
        t.setGravity(Gravity.CENTER);
        t.setPadding((int) (12 * dp), (int) (7 * dp), (int) (12 * dp), (int) (7 * dp));
        t.setOnClickListener(l);
        return t;
    }

    // ================= escritura =================
    private boolean deshacerCorreccion(InputConnection ic, String orig, String nueva) {
        String b = antes();
        if (b.length() < nueva.length() + 1) return false;
        String fin = b.substring(b.length() - nueva.length() - 1);
        if (!fin.startsWith(nueva)) return false;
        ic.beginBatchEdit();
        ic.deleteSurroundingText(nueva.length() + 1, 0);
        ic.commitText(orig, 1);
        ic.endBatchEdit();
        if (!sinAprender) pred.conservar(orig);
        return true;
    }

    private void borrar(InputConnection ic) {
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) { ic.commitText("", 1); return; }
        String b = antes();
        if (b.isEmpty()) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); return; }
        BreakIterator bi = BreakIterator.getCharacterInstance();
        bi.setText(b);
        int fin = bi.last(), ini = bi.previous();
        int n = ini == BreakIterator.DONE ? 1 : fin - ini;
        ic.deleteSurroundingText(Math.max(1, n), 0);
    }

    private void espacio(InputConnection ic) {
        String b = antes();
        long now = SystemClock.uptimeMillis();
        if (dobleEspacio && now - ultimoEspacio < 700 && b.length() >= 2 && b.endsWith(" ") && Character.isLetterOrDigit(b.charAt(b.length() - 2))) {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(1, 0);
            ic.commitText(". ", 1);
            ic.endBatchEdit();
            ultimoEspacio = 0;
            return;
        }
        ultimoEspacio = now;
        String par = Predictor.parcial(b);
        String prev = Predictor.palabraAnterior(b, par);
        ic.beginBatchEdit();
        if (!par.isEmpty()) {
            String fix = autoCorregir ? pred.corregir(par, prev, Predictor.palabraAntesDeAnterior(b, par)) : null;
            if (fix != null) {
                ic.deleteSurroundingText(par.length(), 0); ic.commitText(fix, 1);
                corrOriginal = par; corrNueva = fix; par = fix;
            }
            if (!sinAprender) pred.aprender(Predictor.palabraAntesDeAnterior(b, Predictor.parcial(b)), prev, par);
        }
        ic.commitText(" ", 1);
        ic.endBatchEdit();
        if (corrNueva != null && vista != null) vista.avisarCorreccion();
    }

    private void puntuacion(InputConnection ic, String p) {
        String b = antes();
        // en correos, webs, campos numéricos y después de un número el signo va pegado: gmail.com, 1.500, 3,5 (v2.9)
        if (tecnico || numerico || (!b.isEmpty() && Character.isDigit(b.charAt(b.length() - 1)))) {
            ic.commitText(p, 1);
            return;
        }
        String par = Predictor.parcial(b);
        ic.beginBatchEdit();
        if (!par.isEmpty()) {
            String fix = autoCorregir ? pred.corregir(par, Predictor.palabraAnterior(b, par), Predictor.palabraAntesDeAnterior(b, par)) : null;
            if (fix != null) { ic.deleteSurroundingText(par.length(), 0); ic.commitText(fix, 1); corrOriginal = par; corrNueva = fix; par = fix; }
            if (!sinAprender) pred.aprender(Predictor.palabraAntesDeAnterior(b, Predictor.parcial(b)), Predictor.palabraAnterior(b, Predictor.parcial(b)), par);
        } else if (b.endsWith(" ")) {
            ic.deleteSurroundingText(1, 0);
        }
        ic.commitText(p + " ", 1);
        ic.endBatchEdit();
    }

    /** Igual que los teclados del sistema: si el campo pide una acción (buscar, enviar, ir…) se ejecuta;
     *  si no, se manda la tecla Enter real (así también funciona en buscadores web y salta de línea en textos largos). */
    private void retorno(InputConnection ic) {
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei != null && (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0) {
            if (ei.actionLabel != null && ei.actionLabel.length() > 0 && ei.actionId != 0) { ic.performEditorAction(ei.actionId); return; }
            int accion = ei.imeOptions & EditorInfo.IME_MASK_ACTION;
            if (accion != EditorInfo.IME_ACTION_NONE && accion != EditorInfo.IME_ACTION_UNSPECIFIED) {
                ic.performEditorAction(accion);
                return;
            }
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    }

    /** Dictado por voz del teléfono (Google o Samsung); si no hay, muestra el selector de teclados. */
    private void dictado() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm == null) return;
        try {
            for (InputMethodInfo im : imm.getEnabledInputMethodList())
                for (InputMethodSubtype st : imm.getEnabledInputMethodSubtypeList(im, true))
                    if ("voice".equals(st.getMode())) { switchInputMethod(im.getId(), st); return; }
        } catch (Exception ignored) {}
        imm.showInputMethodPicker();
    }
}
