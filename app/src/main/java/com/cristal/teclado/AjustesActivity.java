package com.cristal.teclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Centro de ajustes de Aura Keyboard, por secciones y con vista previa en vivo. */
public class AjustesActivity extends Activity {

    private interface Num { int get(); void set(int v); }
    private interface Bool { boolean get(); void set(boolean v); }

    private static final String[][] SECCIONES = {
        {"temas", "Apariencia", "Colores, forma y cristal", "◐"},
        {"efectos", "Efectos", "14 efectos al tocar", "✦"},
        {"teclas", "Teclas y barra", "Accesos y herramientas", "⌨"},
        {"sonidos", "Sonido", "Sonido y vibración", "♪"},
        {"escritura", "Escritura", "Corrección y gestos", "✎"},
        {"mas", "Más", "Portapapeles y memoria", "⋯"}};
    private static final boolean[] CON_VISTA = {true, true, true, false, false, false};

    private static final int[] PALETA = {
        Color.rgb(79, 163, 255), Color.rgb(76, 224, 138), Color.rgb(255, 216, 77), Color.rgb(255, 154, 61),
        Color.rgb(255, 111, 181), Color.rgb(178, 124, 255), Color.rgb(61, 224, 230), Color.rgb(255, 90, 90),
        Color.WHITE, Color.rgb(30, 30, 34), Color.rgb(232, 224, 216), Color.rgb(92, 80, 70)};

    private SharedPreferences prefs;
    private float dp;
    private Estilo ed;
    private LinearLayout col;
    private ScrollView scroll;
    private FrameLayout marcoVista;
    private TecladoView vista;
    private Respuesta respuesta;
    private String seccion; // null = inicio
    private String avanzadoDe; // sección que tiene "Avanzado" abierto (se cierra al salir)
    private TextView estado;
    private int fondoPrueba = 0;
    private boolean vistaDeSeccion = true, tecladoAbierto;

    private void actualizarVista() { marcoVista.setVisibility(vistaDeSeccion && !tecladoAbierto ? View.VISIBLE : View.GONE); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(TecladoService.PREFS, MODE_PRIVATE);
        dp = getResources().getDisplayMetrics().density;
        respuesta = new Respuesta(this);
        Window w = getWindow();
        w.setStatusBarColor(Color.rgb(24, 22, 30));
        w.setNavigationBarColor(Color.rgb(18, 17, 22));

        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{Color.rgb(40, 34, 52), Color.rgb(22, 20, 28), Color.rgb(18, 30, 44)}));

        scroll = new ScrollView(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (20 * dp);
        col.setPadding(p, (int) (22 * dp), p, p);
        scroll.addView(col);
        raiz.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        marcoVista = new FrameLayout(this);
        vista = new TecladoView(this, prefs, new TecladoView.Listener() {
            @Override public void onTecla(TecladoView.Tecla t) { if (t.tipo == TecladoView.T_MODO) vista.setModo(t.modo); }
            @Override public void onTeclaLarga(TecladoView.Tecla t) { if (t.tipo == TecladoView.T_MODO) vista.setModo(TecladoView.MODO_EMOJI); }
            @Override public void onSugerencia(int i) {}
            @Override public void onCursor(int pasos) {}
            @Override public void onHerramienta(String id) { Toast.makeText(AjustesActivity.this, Datos.nombreHerramienta(id) + " (funciona dentro del teclado)", Toast.LENGTH_SHORT).show(); }
            @Override public void onBorrarPalabra() {}
            @Override public void onGestoBarra(int d) {}
            @Override public void onDeslizar(float[] xs, float[] ys, int n) {}
        });
        vista.setSugerencias(new String[]{"Hola", "Qué", "Buenas"}, false);
        marcoVista.addView(vista, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        raiz.addView(marcoVista, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(raiz);
        // si se abre el teclado del teléfono, la vista previa se esconde para no verlos encimados
        raiz.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            android.graphics.Rect r = new android.graphics.Rect();
            getWindow().getDecorView().getWindowVisibleDisplayFrame(r);
            int total = getWindow().getDecorView().getRootView().getHeight();
            boolean abierto = total - r.bottom > 160 * dp;
            if (abierto != tecladoAbierto) { tecladoAbierto = abierto; actualizarVista(); }
        });

        ed = Estilo.actual(prefs);
        pintarFondoPrueba();
        String s = getIntent().getStringExtra("seccion");
        abrir(s);
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); abrir(i.getStringExtra("seccion")); }
    @Override protected void onResume() { super.onResume(); revisarEstado(); }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) revisarEstado(); }
    @Override protected void onDestroy() { respuesta.liberar(); vista.liberar(); super.onDestroy(); }
    @Override public void onBackPressed() { if (seccion != null) abrir(null); else super.onBackPressed(); }

    // ================= navegación =================
    private void grupo(String t) { col.addView(titulo(t), margen(26, 6)); }

    /** Ajustes cortos (v3.0): lo básico queda a la vista y el resto se abre con "Avanzado". */
    private void avanzado(final Runnable resto) {
        if (seccion != null && seccion.equals(avanzadoDe)) { grupo("Avanzado"); resto.run(); return; }
        final TextView b = texto("Avanzado  ▾", 15, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, (int) (14 * dp), 0, (int) (14 * dp));
        b.setBackground(caja(Color.argb(26, 255, 255, 255), 16));
        b.setOnClickListener(v -> {
            avanzadoDe = seccion;
            col.removeView(b);
            grupo("Avanzado");
            resto.run();
            refrescar();
        });
        col.addView(b, margen(20, 8));
    }

    private void abrir(String id) {
        if ("memoria".equals(id)) id = "mas";
        if ("diseno".equals(id) || "apariencia".equals(id)) id = "temas";
        if ("barra".equals(id)) id = "teclas";
        if (id == null || !id.equals(seccion)) avanzadoDe = null;
        seccion = id;
        col.removeAllViews();
        estado = null;
        boolean conVista = id == null;
        for (int i = 0; i < SECCIONES.length; i++) if (SECCIONES[i][0].equals(id)) conVista = CON_VISTA[i];
        vistaDeSeccion = conVista;
        actualizarVista();
        if (id == null) { inicio(); }
        else {
            String nombre = id;
            for (String[] s : SECCIONES) if (s[0].equals(id)) nombre = s[1];
            TextView atras = texto("‹  Ajustes", 15, true);
            atras.setAlpha(.75f);
            atras.setPadding(0, 0, 0, (int) (6 * dp));
            atras.setOnClickListener(v -> abrir(null));
            col.addView(atras);
            col.addView(texto(nombre, 26, true), margen(0, 16));
            switch (id) {
                case "temas": apariencia(); break;
                case "efectos": efectos(); break;
                case "teclas": teclas(); break;
                case "sonidos": sonidos(); break;
                case "escritura": idioma(); break;
                case "mas":
                    portapapeles("");
                    avanzado(() -> {
                        col.addView(deslizadorPref("Máximo de elementos (sin contar fijados)", "clipMax", 30, 5, 100));
                        grupo("Memoria (RAM)"); memoria(); grupo("Restablecer"); restablecer();
                    });
                    break;
            }
        }
        scroll.scrollTo(0, 0);
        refrescar();
    }

    private void inicio() {
        // cabecera con el logo
        LinearLayout cab = new LinearLayout(this);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.logo);
        logo.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        logo.setClipToOutline(true);
        logo.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 18 * dp); }
        });
        cab.addView(logo, new LinearLayout.LayoutParams((int) (60 * dp), (int) (60 * dp)));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding((int) (14 * dp), 0, 0, 0);
        tx.addView(texto("Aura Keyboard", 26, true));
        String ver = "";
        try { ver = "v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignorada) { }
        TextView tv = texto(ver, 12, false); tv.setAlpha(.5f); tx.addView(tv);
        estado = texto("", 13, false);
        estado.setAlpha(.75f);
        tx.addView(estado);
        cab.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(cab, margen(0, 16));

        LinearLayout pasos = new LinearLayout(this);
        Button p1 = boton("Activar", v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        Button p2 = boton("Elegir teclado", v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = (int) (8 * dp);
        pasos.addView(p1, lp);
        pasos.addView(p2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(pasos, margen(0, 18));

        // estilos listos: un toque y cambia todo
        col.addView(titulo("Estilos listos"));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout fila = new LinearLayout(this);
        hs.addView(fila);
        for (final String nombre : Estilo.PRESETS.keySet()) {
            final Estilo pre = Estilo.PRESETS.get(nombre);
            Estilo vis = pre.resolver(this);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.BOTTOM);
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Estilo.conAlfa(vis.fondoA, 255), Estilo.conAlfa(vis.fondoB, 255)});
            d.setCornerRadius(20 * dp);
            d.setStroke((int) (2 * dp), Estilo.conAlfa(vis.color, 210));
            card.setBackground(d);
            card.setPadding((int) (12 * dp), (int) (10 * dp), (int) (12 * dp), (int) (10 * dp));
            LinearLayout puntos = new LinearLayout(this);
            for (int k = 0; k < 3; k++) {
                View pt = new View(this);
                GradientDrawable pd = new GradientDrawable(); pd.setShape(GradientDrawable.OVAL);
                pd.setColor(k == 0 ? Estilo.conAlfa(vis.tecla, 255) : k == 1 ? vis.color : Estilo.conAlfa(vis.especial, 255));
                pd.setStroke((int) dp, Color.argb(90, 255, 255, 255));
                pt.setBackground(pd);
                LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams((int) (16 * dp), (int) (16 * dp));
                pl.rightMargin = (int) (5 * dp);
                puntos.addView(pt, pl);
            }
            card.addView(puntos);
            TextView t = texto(nombre, 14, true);
            t.setTextColor(vis.texto);
            t.setSingleLine(true);
            card.addView(t, margen(26, 0));
            card.setOnClickListener(v -> {
                ed = pre.copia(); guardar();
                Toast.makeText(this, "Estilo: " + nombre, Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams((int) (132 * dp), (int) (96 * dp));
            cl.rightMargin = (int) (10 * dp);
            fila.addView(card, cl);
        }
        col.addView(hs, margen(0, 18));

        EditText prueba = campo("Prueba el teclado aquí…");
        col.addView(prueba, margen(0, 18));

        col.addView(titulo("Personalizar"));
        LinearLayout fl = null;
        for (int i = 0; i < SECCIONES.length; i++) {
            final String[] s = SECCIONES[i];
            if (i % 2 == 0) { fl = new LinearLayout(this); col.addView(fl, margen(0, 10)); }
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(caja(Color.argb(26, 255, 255, 255), 22));
            card.setPadding((int) (16 * dp), (int) (14 * dp), (int) (16 * dp), (int) (14 * dp));
            TextView g = texto(s[3], 24, false);
            card.addView(g);
            card.addView(texto(s[1], 16, true), margen(8, 0));
            TextView d = texto(s[2], 12, false);
            d.setAlpha(.6f);
            card.addView(d);
            card.setOnClickListener(v -> abrir(s[0]));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 2 == 0) cp.rightMargin = (int) (10 * dp);
            fl.addView(card, cp);
        }
        revisarEstado();
    }

    private void revisarEstado() {
        if (estado == null) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        boolean activo = false;
        if (imm != null) for (InputMethodInfo i : imm.getEnabledInputMethodList()) if (i.getPackageName().equals(getPackageName())) activo = true;
        String actual = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean elegido = actual != null && actual.startsWith(getPackageName() + "/");
        estado.setText(elegido ? "● Activo en tu teléfono" : activo ? "Falta elegirlo como teclado" : "Primero actívalo");
    }

    // ================= secciones =================
    private void apariencia() {
        temas();
        col.addView(deslizador("Opacidad del fondo", 30, 100, "%", new Num() {
            public int get() { return ed.opacidad; } public void set(int v) { ed.opacidad = v; } }), margen(0, 6));
        col.addView(deslizador("Altura del teclado", 75, 135, "%", new Num() { public int get() { return ed.altura; } public void set(int v) { ed.altura = v; } }));
        avanzado(() -> {
            colores();
            grupo("Diseño");
            diseno();
            grupo("Cristal");
            col.addView(etiqueta("Fondo de prueba (para ver la transparencia)"));
            col.addView(chips(new String[]{"App clara", "App oscura", "Colores"}, () -> fondoPrueba, v -> { fondoPrueba = v; pintarFondoPrueba(); }), margen(0, 16));
            col.addView(interruptor("Velo de cristal (brillo superior)", new Bool() {
                public boolean get() { return ed.velo; } public void set(boolean v) { ed.velo = v; } }));
            col.addView(interruptor("Textura esmerilada", new Bool() {
                public boolean get() { return ed.grano; } public void set(boolean v) { ed.grano = v; } }));
            col.addView(interruptorPref("Animación 3D al aparecer", "animar", false));
            col.addView(interruptorPref("Desenfoque real detrás (Android 12+)", "desenfoque", true));
        });
    }

    private void temas() {
        col.addView(titulo("Presets"));
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout fila = null;
        int n = 0;
        for (final String nombre : Estilo.PRESETS.keySet()) {
            if (n % 2 == 0) { fila = new LinearLayout(this); grid.addView(fila, margen(0, 8)); }
            final Estilo pre = Estilo.PRESETS.get(nombre);
            Estilo vis = pre.resolver(this);
            TextView c = texto(nombre, 14, true);
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Estilo.conAlfa(vis.fondoA, 255), Estilo.conAlfa(vis.fondoB, 255)});
            d.setCornerRadius(16 * dp);
            d.setStroke((int) (2 * dp), Estilo.conAlfa(vis.color, 200));
            c.setBackground(d);
            c.setTextColor(vis.texto);
            c.setGravity(Gravity.CENTER);
            c.setMinHeight((int) (54 * dp));
            c.setOnClickListener(v -> {
                ed = pre.copia();
                guardar();
                Toast.makeText(this, "Tema: " + nombre, Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (n % 2 == 0) lp.rightMargin = (int) (8 * dp);
            fila.addView(c, lp);
            n++;
        }
        if (n % 2 == 1) fila.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        col.addView(grid, margen(0, 16));
    }

    private void colores() {
        col.addView(titulo("Colores del tema actual"));
        selectorColor("Fondo", new Num() { public int get() { return ed.fondoA; }
            public void set(int v) { ed.fondoA = v; ed.fondoB = oscurecer(v, .78f); } }, true);
        selectorColor("Teclas", new Num() { public int get() { return ed.tecla; } public void set(int v) { ed.tecla = v; } }, true);
        selectorColor("Teclas especiales", new Num() { public int get() { return ed.especial; } public void set(int v) { ed.especial = v; } }, true);
        selectorColor("Texto de letras", new Num() { public int get() { return ed.texto; } public void set(int v) { ed.texto = v; } }, false);
        selectorColor("Texto de símbolos y especiales", new Num() { public int get() { return ed.textoEsp; } public void set(int v) { ed.textoEsp = v; } }, false);
        selectorColor("Borde del teclado", new Num() { public int get() { return ed.borde; } public void set(int v) { ed.borde = v; } }, true);
        selectorColor("Barra de herramientas", new Num() { public int get() { return ed.barra; } public void set(int v) { ed.barra = v; } }, true);
        nota("Cambiar un color desactiva el modo Automático o Dynamic Colors de ese tema.");

        col.addView(titulo("Mis temas"), margen(16, 0));
        col.addView(boton("Guardar tema actual…", v -> pedirTexto("Nombre del tema", "", nombre -> {
            Estilo.guardarTema(prefs, nombre, ed);
            Toast.makeText(this, "Guardado: " + nombre, Toast.LENGTH_SHORT).show();
            abrir("temas");
        })), margen(0, 10));
        List<String> mios = Estilo.misTemas(prefs);
        if (mios.isEmpty()) nota("Aún no tienes temas guardados. Personaliza uno y guárdalo con un nombre; si usas el mismo nombre se actualiza.");
        for (final String nombre : mios) {
            LinearLayout f = new LinearLayout(this);
            f.setGravity(Gravity.CENTER_VERTICAL);
            f.setBackground(caja(Color.argb(26, 255, 255, 255), 16));
            f.setPadding((int) (14 * dp), (int) (6 * dp), (int) (6 * dp), (int) (6 * dp));
            TextView t = texto(nombre, 15, true);
            t.setEllipsize(TextUtils.TruncateAt.END); t.setSingleLine(true);
            f.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            f.addView(mini("Usar", v -> { Estilo e = Estilo.temaGuardado(prefs, nombre); if (e != null) { ed = e; guardar(); Toast.makeText(this, "Tema: " + nombre, Toast.LENGTH_SHORT).show(); } }));
            f.addView(mini("Duplicar", v -> {
                Estilo e = Estilo.temaGuardado(prefs, nombre);
                if (e == null) return;
                String copia = nombre + " (copia)";
                int k = 2;
                while (Estilo.misTemas(prefs).contains(copia)) copia = nombre + " (copia " + k++ + ")";
                Estilo.guardarTema(prefs, copia, e); abrir("temas");
            }));
            f.addView(mini("Borrar", v -> confirmar("¿Borrar el tema \"" + nombre + "\"?", () -> { Estilo.borrarTema(prefs, nombre); abrir("temas"); })));
            col.addView(f, margen(0, 8));
        }
    }

    private void diseno() {
        col.addView(etiqueta("Forma de las teclas"));
        col.addView(chips(new String[]{"Redondas", "Rectangulares", "Sin fondo"}, () -> ed.forma, v -> { ed.forma = v; guardar(); }), margen(0, 14));
        col.addView(deslizador("Redondez de bordes", 0, 100, "%", new Num() { public int get() { return ed.radio; } public void set(int v) { ed.radio = v; } }));
        col.addView(deslizador("Ancho de las teclas", 60, 100, "%", new Num() { public int get() { return ed.anchura; } public void set(int v) { ed.anchura = v; } }));
        col.addView(deslizador("Separación entre teclas", 0, 14, "", new Num() { public int get() { return ed.separacion; } public void set(int v) { ed.separacion = v; } }));
        col.addView(deslizador("Tamaño de letras", 70, 140, "%", new Num() { public int get() { return ed.letra; } public void set(int v) { ed.letra = v; } }));
        col.addView(deslizador("Tamaño de símbolos e íconos", 70, 140, "%", new Num() { public int get() { return ed.simbolos; } public void set(int v) { ed.simbolos = v; } }));
        col.addView(etiqueta("Texto de la barra espaciadora"), margen(10, 0));
        final EditText esp = campo("espacio");
        esp.setText(prefs.getString("espacio", "espacio"));
        esp.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { prefs.edit().putString("espacio", e.toString()).apply(); refrescar(); }
        });
        col.addView(esp, margen(0, 10));
    }

    private void teclas() {
        col.addView(interruptorPref("Fila de números arriba", "filaNumeros", false));
        col.addView(interruptorPref("Fila de accesos rápidos", "filaAccesos", false));
        col.addView(interruptorPref("Fila de emojis (iOS Liquid)", "emojiFila", true));
        nota("Los accesos rápidos son teclas tuyas: escriben un texto (@, .com, tu correo, tu dirección…) o hacen una acción (pegar, copiar, deshacer…).");
        avanzado(() -> { teclasAvanzado(); grupo("Barra de herramientas"); barra(); });
    }

    private void teclasAvanzado() {
        col.addView(titulo("Accesos rápidos"), margen(12, 0));
        final List<String[]> acc = Datos.accesos(prefs);
        for (int i = 0; i < acc.size(); i++) {
            final int idx = i;
            String[] a = acc.get(i);
            String desc = a[2].isEmpty() ? "Escribe: " + a[1] : "Acción: " + nombreAccion(a[2]);
            col.addView(filaEditable(a[0], desc, idx, acc.size(),
                d -> { mover(acc, idx, d); Datos.guardarAccesos(prefs, acc); abrir("teclas"); },
                () -> { acc.remove(idx); Datos.guardarAccesos(prefs, acc); abrir("teclas"); }), margen(0, 6));
        }
        LinearLayout nuevos = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = (int) (8 * dp);
        nuevos.addView(boton("+ Texto", v -> pedirTexto("Texto que escribirá (correo, dirección, respuesta…)", "", txt ->
            pedirTexto("Nombre corto de la tecla", txt.length() > 8 ? txt.substring(0, 8) : txt, et -> {
                acc.add(new String[]{et, txt, ""}); Datos.guardarAccesos(prefs, acc);
                prefs.edit().putBoolean("filaAccesos", true).apply(); abrir("teclas");
            }))), lp);
        nuevos.addView(boton("+ Acción", v -> {
            final String[] nombres = new String[Datos.ACCIONES.length];
            for (int k = 0; k < nombres.length; k++) nombres[k] = Datos.ACCIONES[k][1];
            new AlertDialog.Builder(this).setTitle("Acción de la tecla").setItems(nombres, (d, k) -> {
                acc.add(new String[]{Datos.ACCIONES[k][1], "", Datos.ACCIONES[k][0]}); Datos.guardarAccesos(prefs, acc);
                prefs.edit().putBoolean("filaAccesos", true).apply(); abrir("teclas");
            }).show();
        }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(nuevos, margen(4, 16));

        col.addView(titulo("Frases frecuentes"));
        nota("Aparecen en la herramienta Frases de la barra.");
        final List<String> fr = Datos.frases(prefs);
        for (int i = 0; i < fr.size(); i++) {
            final int idx = i;
            col.addView(filaEditable(fr.get(i), null, idx, fr.size(),
                d -> { mover(fr, idx, d); Datos.guardarFrases(prefs, fr); abrir("teclas"); },
                () -> { fr.remove(idx); Datos.guardarFrases(prefs, fr); abrir("teclas"); }), margen(0, 6));
        }
        col.addView(boton("+ Frase", v -> pedirTexto("Nueva frase", "", t -> { fr.add(t); Datos.guardarFrases(prefs, fr); abrir("teclas"); })), margen(4, 10));
    }

    private void barra() {
        nota("Toca el botón de cuatro puntos del teclado para abrir la barra. Elige qué herramientas aparecen y en qué orden.");
        final List<String> orden = Datos.ordenHerramientas(prefs);
        for (int i = 0; i < orden.size(); i++) {
            final int idx = i;
            final String id = orden.get(i);
            LinearLayout f = new LinearLayout(this);
            f.setGravity(Gravity.CENTER_VERTICAL);
            f.setBackground(caja(Color.argb(26, 255, 255, 255), 16));
            f.setPadding((int) (6 * dp), (int) (2 * dp), (int) (6 * dp), (int) (2 * dp));
            Switch sw = new Switch(this);
            sw.setText(Datos.nombreHerramienta(id));
            sw.setTextColor(Color.WHITE);
            sw.setTextSize(15);
            sw.setChecked(Datos.herramientaVisible(prefs, id));
            sw.setOnCheckedChangeListener((v, on) -> { Datos.setVisible(prefs, id, on); refrescar(); });
            f.addView(sw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (idx > 0) f.addView(mini("↑", v -> { mover(orden, idx, -1); Datos.guardarOrden(prefs, orden); abrir("barra"); }));
            if (idx < orden.size() - 1) f.addView(mini("↓", v -> { mover(orden, idx, 1); Datos.guardarOrden(prefs, orden); abrir("barra"); }));
            col.addView(f, margen(0, 6));
        }
        col.addView(interruptorPref("Dejar la barra abierta", "barraAbierta", false), margen(10, 0));
    }

    /** Cada efecto es un botón que se enciende o apaga; se pueden combinar. */
    private void efectos() {
        col.addView(titulo("Combos listos"));
        final String[] nombres = {"Suave", "Neón", "Fiesta", "Cristal", "Amor", "Ninguno"};
        col.addView(chips(nombres, () -> -1, v -> {
            ed.iluminar = ed.onda = ed.chispas = ed.destello = ed.rebote = ed.escala = ed.glow = false;
            ed.neon = ed.pulso = ed.gota = ed.estrellas = ed.corazones = ed.confeti = false;
            ed.torcer = v != 5;
            switch (v) {
                case 0: ed.iluminar = true; ed.escala = true; ed.destello = true; break;
                case 1: ed.neon = true; ed.pulso = true; ed.escala = true; ed.modoColor = Estilo.COLOR_ARCOIRIS; break;
                case 2: ed.iluminar = true; ed.onda = true; ed.confeti = true; ed.rebote = true; ed.modoColor = Estilo.COLOR_ALEATORIO; break;
                case 3: ed.destello = true; ed.gota = true; ed.glow = true; ed.escala = true; break;
                case 4: ed.corazones = true; ed.iluminar = true; ed.escala = true; ed.modoColor = Estilo.COLOR_FIJO; ed.color = Color.rgb(255, 111, 181); break;
            }
            guardar(); abrir("efectos");
        }), margen(0, 16));
        col.addView(deslizador("Intensidad", 40, 150, "%", new Num() { public int get() { return ed.intensidad; } public void set(int v) { ed.intensidad = v; } }));
        nota("Prueba tocando el teclado de abajo. Los efectos solo se animan al tocar; en reposo no gastan batería.");
        avanzado(this::efectosAvanzado);
    }

    private void efectosAvanzado() {
        col.addView(titulo("Efectos al tocar (toca para activar)"));
        final String[] et = {"Torcer 3D", "Luz", "Onda", "Destello", "Neón", "Pulso", "Gotas", "Chispas", "Estrellas", "Corazones", "Confeti", "Halo", "Hundir", "Rebote"};
        final Bool[] bs = {
            new Bool() { public boolean get() { return ed.torcer; } public void set(boolean v) { ed.torcer = v; } },
            new Bool() { public boolean get() { return ed.iluminar; } public void set(boolean v) { ed.iluminar = v; } },
            new Bool() { public boolean get() { return ed.onda; } public void set(boolean v) { ed.onda = v; } },
            new Bool() { public boolean get() { return ed.destello; } public void set(boolean v) { ed.destello = v; } },
            new Bool() { public boolean get() { return ed.neon; } public void set(boolean v) { ed.neon = v; } },
            new Bool() { public boolean get() { return ed.pulso; } public void set(boolean v) { ed.pulso = v; } },
            new Bool() { public boolean get() { return ed.gota; } public void set(boolean v) { ed.gota = v; } },
            new Bool() { public boolean get() { return ed.chispas; } public void set(boolean v) { ed.chispas = v; } },
            new Bool() { public boolean get() { return ed.estrellas; } public void set(boolean v) { ed.estrellas = v; } },
            new Bool() { public boolean get() { return ed.corazones; } public void set(boolean v) { ed.corazones = v; } },
            new Bool() { public boolean get() { return ed.confeti; } public void set(boolean v) { ed.confeti = v; } },
            new Bool() { public boolean get() { return ed.glow; } public void set(boolean v) { ed.glow = v; } },
            new Bool() { public boolean get() { return ed.escala; } public void set(boolean v) { ed.escala = v; } },
            new Bool() { public boolean get() { return ed.rebote; } public void set(boolean v) { ed.rebote = v; } }};
        LinearLayout fila = null;
        for (int i = 0; i < et.length; i++) {
            if (i % 3 == 0) { fila = new LinearLayout(this); col.addView(fila, margen(0, 8)); }
            final Bool b = bs[i];
            final TextView c = texto(et[i], 14, true);
            c.setGravity(Gravity.CENTER);
            c.setPadding(0, (int) (12 * dp), 0, (int) (12 * dp));
            final Runnable pintar = () -> {
                GradientDrawable d = caja(b.get() ? Color.argb(215, 255, 255, 255) : Color.argb(30, 255, 255, 255), 16);
                d.setStroke((int) dp, Color.argb(70, 255, 255, 255));
                c.setBackground(d);
                c.setTextColor(b.get() ? Color.rgb(30, 26, 36) : Color.WHITE);
            };
            pintar.run();
            c.setOnClickListener(v -> { b.set(!b.get()); pintar.run(); guardar(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 3 < 2) lp.rightMargin = (int) (8 * dp);
            fila.addView(c, lp);
        }
        if (et.length % 3 != 0) for (int k = et.length % 3; k < 3; k++) fila.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        grupo("Color de la luz");
        col.addView(chips(new String[]{"Arcoíris", "Un color", "Aleatorio", "Aura"}, () -> ed.modoColor, v -> { ed.modoColor = v; guardar(); }), margen(0, 12));
        selectorColor("Color fijo", new Num() { public int get() { return ed.color; } public void set(int v) { ed.color = v; ed.modoColor = Estilo.COLOR_FIJO; } }, false);
        col.addView(deslizador("Duración", 40, 200, "%", new Num() { public int get() { return ed.duracion; } public void set(int v) { ed.duracion = v; } }));
    }

    private void sonidos() {
        col.addView(interruptor("Sonido al escribir", new Bool() { public boolean get() { return ed.sonido; } public void set(boolean v) { ed.sonido = v; } }));
        col.addView(deslizador("Volumen", 5, 100, "%", new Num() { public int get() { return ed.volumen; } public void set(int v) { ed.volumen = v; } }));
        grupo("Vibración");
        col.addView(interruptor("Vibrar al escribir", new Bool() { public boolean get() { return ed.vibrar; } public void set(boolean v) { ed.vibrar = v; } }));
        col.addView(deslizador("Intensidad", 5, 100, "%", new Num() { public int get() { return ed.vibInt; } public void set(int v) { ed.vibInt = v; respuesta.vibrar(prefs, Respuesta.TIPO_LETRA, v); } }));
        nota("Respeta el modo silencio y vibración del teléfono.");
        avanzado(() -> { sonidosAvanzado(); vibracion(); });
    }

    private void sonidosAvanzado() {
        col.addView(etiqueta("Tipo de sonido"));
        col.addView(chips(Respuesta.SONIDOS, () -> ed.tipoSonido, v -> { ed.tipoSonido = v; guardar(); respuesta.sonar(v, Respuesta.TIPO_LETRA, ed.volumen); }), margen(0, 12));
        LinearLayout f = new LinearLayout(this);
        String[] n = {"Letra", "Espacio", "Borrar", "Enviar"};
        final int[] t = {Respuesta.TIPO_LETRA, Respuesta.TIPO_ESPACIO, Respuesta.TIPO_BORRAR, Respuesta.TIPO_ENVIAR};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) lp.rightMargin = (int) (6 * dp);
            f.addView(boton(n[i], v -> respuesta.sonar(ed.tipoSonido, t[k], ed.volumen)), lp);
        }
        col.addView(etiqueta("Probar sonido"), margen(10, 0));
        col.addView(f, margen(0, 10));
    }

    private void vibracion() {
        col.addView(titulo("Vibrar en"), margen(10, 0));
        col.addView(interruptorPref("Letras y números", "vibLetras", true));
        col.addView(interruptorPref("Teclas especiales (⇧, 123, barra)", "vibEspeciales", true));
        col.addView(interruptorPref("Borrar", "vibBorrar", true));
        col.addView(interruptorPref("Enviar / continuar", "vibEnviar", true));
        col.addView(boton("Probar vibración", v -> respuesta.vibrar(prefs, Respuesta.TIPO_ENVIAR, ed.vibInt)), margen(10, 0));
        nota("Las vibraciones son cortas (9–22 ms) para que se sientan suaves.");
    }

    private void gestos() {
        col.addView(interruptorPref("Deslizar en espacio mueve el cursor", "gestoCursor", true));
        col.addView(interruptorPref("Deslizar a la izquierda desde ⌫ borra palabras", "gestoBorrar", true));
        col.addView(interruptorPref("Deslizar en las sugerencias: ← deshace, → rehace", "gestoBarra", true));
        col.addView(interruptorPref("Mantener 123 abre los emojis", "gestoEmoji", true));
        nota("Siempre activos: mantener una vocal para tildes (á é í ó ú), n para ñ, ? para ¿ y ! para ¡; mantener espacio para cambiar de teclado; tocar ⌫ justo después de una corrección la deshace.");
    }

    private void portapapeles(String filtro) {
        col.addView(interruptorPref("Guardar lo que copio", "clipGuardar", true));
        col.addView(interruptorPref("Borrar lo copiado después de 1 hora (menos lo fijado)", "clipVence", true));
        nota("Todo queda solo en tu teléfono. Lo que una app marca como sensible (contraseñas, códigos) no se guarda, ni lo copiado en campos de contraseña. Android solo deja leer el portapapeles al teclado mientras está en uso.");
        final EditText buscar = campo("Buscar…");
        buscar.setText(filtro);
        col.addView(buscar, margen(6, 10));
        final LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        col.addView(lista);
        final Runnable pintar = new Runnable() {
            @Override public void run() {
                lista.removeAllViews();
                final String q = buscar.getText().toString().toLowerCase();
                final List<Datos.Clip> todos = Datos.portapapeles(prefs);
                int n = 0;
                for (final Datos.Clip c : todos) {
                    if (!q.isEmpty() && !c.texto.toLowerCase().contains(q) && !Datos.categoria(c.texto).toLowerCase().contains(q)) continue;
                    n++;
                    final Runnable yo = this;
                    LinearLayout f = new LinearLayout(AjustesActivity.this);
                    f.setGravity(Gravity.CENTER_VERTICAL);
                    f.setBackground(caja(Color.argb(26, 255, 255, 255), 14));
                    f.setPadding((int) (12 * dp), (int) (8 * dp), (int) (4 * dp), (int) (8 * dp));
                    LinearLayout tx = new LinearLayout(AjustesActivity.this);
                    tx.setOrientation(LinearLayout.VERTICAL);
                    TextView cat = texto((c.fijado ? "📌 " : "") + Datos.categoria(c.texto), 11, false);
                    cat.setAlpha(.6f);
                    TextView cu = texto(c.texto, 14, false);
                    cu.setMaxLines(3); cu.setEllipsize(TextUtils.TruncateAt.END);
                    tx.addView(cat); tx.addView(cu);
                    tx.setOnClickListener(v -> {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("Aura", c.texto));
                        Toast.makeText(AjustesActivity.this, "Copiado", Toast.LENGTH_SHORT).show();
                    });
                    f.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    f.addView(mini(c.fijado ? "Soltar" : "Fijar", v -> {
                        for (Datos.Clip x : todos) if (x.texto.equals(c.texto)) x.fijado = !x.fijado;
                        Datos.guardarClips(prefs, todos); yo.run();
                    }));
                    f.addView(mini("✕", v -> {
                        todos.remove(c); Datos.guardarClips(prefs, todos); yo.run();
                    }));
                    lista.addView(f, margen(0, 6));
                }
                if (n == 0) { TextView t = texto(q.isEmpty() ? "El historial está vacío." : "Nada coincide.", 14, false); t.setAlpha(.6f); lista.addView(t); }
            }
        };
        buscar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { pintar.run(); }
        });
        pintar.run();
        col.addView(boton("Borrar todo lo no fijado", v -> confirmar("¿Borrar el historial (menos los fijados)?", () -> {
            List<Datos.Clip> l = Datos.portapapeles(prefs);
            List<Datos.Clip> fij = new ArrayList<>();
            for (Datos.Clip c : l) if (c.fijado) fij.add(c);
            Datos.guardarClips(prefs, fij); pintar.run();
        })), margen(10, 0));
    }

    private void idioma() {
        nota("Idioma: Español (Latinoamérica), con 40.000 palabras y aprendizaje de tus palabras.");
        col.addView(interruptorPref("Texto predictivo", "predecir", true));
        col.addView(interruptorPref("Corrección automática", "autocorregir", true));
        col.addView(interruptorPref("Escritura deslizante", "deslizar", true));
        col.addView(interruptorPref("Mayúscula al iniciar frase", "autoMayus", true));
        nota("En contraseñas no aprende ni sugiere. En correos y enlaces no corrige.");
        avanzado(() -> { idiomaAvanzado(); grupo("Gestos"); gestos(); });
    }

    private void idiomaAvanzado() {
        col.addView(interruptorPref("Vista previa al pulsar una letra", "vistaPrevia", true));
        col.addView(interruptorPref("Doble espacio pone punto", "dobleEspacio", true));
        col.addView(titulo("Diccionario personal"), margen(14, 0));
        final TextView cont = texto("", 14, false);
        cont.setAlpha(.8f);
        final Runnable contar = () -> {
            int n = Predictor.aprendidas(prefs).size();
            cont.setText(n == 0 ? "Aún no ha aprendido palabras. Aprende solo mientras escribes." : "Ha aprendido " + n + " palabras tuyas.");
        };
        contar.run();
        col.addView(cont, margen(0, 8));
        col.addView(boton("Agregar palabra", v -> pedirTexto("Palabra (nombres, marcas, jerga…)", "", w -> {
            if (Predictor.agregarPalabra(prefs, w)) { Toast.makeText(this, "Agregada: " + w, Toast.LENGTH_SHORT).show(); contar.run(); }
            else Toast.makeText(this, "Escribe una sola palabra", Toast.LENGTH_SHORT).show();
        })), margen(0, 8));
        col.addView(boton("Ver y quitar palabras aprendidas", v -> {
            final List<String> ws = Predictor.aprendidas(prefs);
            if (ws.isEmpty()) { Toast.makeText(this, "Todavía no hay palabras aprendidas", Toast.LENGTH_SHORT).show(); return; }
            final List<String> l = ws.size() > 300 ? ws.subList(0, 300) : ws;
            final boolean[] m = new boolean[l.size()];
            new AlertDialog.Builder(this).setTitle("Marca las que quieres quitar")
                .setMultiChoiceItems(l.toArray(new String[0]), m, (d, i, on) -> m[i] = on)
                .setPositiveButton("Quitar", (d, i) -> {
                    List<String> fuera = new ArrayList<>();
                    for (int k = 0; k < m.length; k++) if (m[k]) fuera.add(l.get(k));
                    Predictor.quitarPalabras(prefs, fuera); contar.run();
                }).setNegativeButton("Cancelar", null).show();
        }), margen(0, 8));
        col.addView(boton("Olvidar todo lo aprendido", v -> confirmar("¿Borrar todas las palabras aprendidas?", () -> { Predictor.borrarAprendido(prefs); contar.run(); })), margen(0, 8));
        nota("La IA de escritura no está incluida: el teclado funciona sin internet y no envía lo que escribes.");
    }

    private void memoria() {
        final TextView uso = texto("", 22, true);
        col.addView(uso, margen(0, 4));
        final TextView det = texto("", 13, false);
        det.setAlpha(.65f);
        col.addView(det, margen(0, 12));
        final Runnable medir = () -> {
            Runtime rt = Runtime.getRuntime();
            long heap = (rt.totalMemory() - rt.freeMemory()) / 1048576;
            android.os.Debug.MemoryInfo mi = new android.os.Debug.MemoryInfo();
            android.os.Debug.getMemoryInfo(mi);
            uso.setText("Total: " + (mi.getTotalPss() / 1024) + " MB");
            det.setText("Java: " + heap + " MB · Nativa: " + (android.os.Debug.getNativeHeapAllocatedSize() / 1048576) + " MB\nEs lo que usa Aura Keyboard ahora mismo (ajustes y teclado comparten proceso).");
        };
        medir.run();
        col.addView(boton("Actualizar medición", v -> { System.gc(); medir.run(); }), margen(0, 16));
        col.addView(etiqueta("Modo de memoria"));
        col.addView(chips(new String[]{"Normal", "Ahorro", "Mínimo"}, () -> prefs.getInt("ramModo", 0), v -> {
            prefs.edit().putInt("ramModo", v).apply(); refrescar();
            System.gc(); col.postDelayed(medir, 400);
        }), margen(0, 10));
        nota("Normal: diccionario de 40.000 palabras y textura esmerilada.\nAhorro: 12.000 palabras, sin textura, y suelta sonidos y caché al cerrar el teclado.\nMínimo: solo el vocabulario básico (sin el diccionario grande); sugiere menos palabras. Aprende tus palabras igual.\nEn los tres modos el corrector deja quietas las palabras bien escritas, aunque sean raras.");
        nota("El cambio de diccionario se aplica la próxima vez que abras el teclado. También abres esta pantalla con la herramienta Memoria de la barra.");
    }

    private void restablecer() {
        col.addView(boton("Restablecer apariencia (tema Automático)", v -> confirmar("¿Volver al tema y diseño de fábrica?", () -> {
            prefs.edit().remove("estilo").remove("espacio").apply();
            ed = Estilo.actual(prefs); refrescar(); Toast.makeText(this, "Listo", Toast.LENGTH_SHORT).show();
        })), margen(0, 8));
        col.addView(boton("Restablecer barra, accesos y frases", v -> confirmar("¿Volver a la barra, accesos y frases de fábrica?", () -> {
            prefs.edit().remove("barraOrden").remove("barraOcultas").remove("accesos").remove("frases").remove("filaAccesos").apply();
            refrescar(); Toast.makeText(this, "Listo", Toast.LENGTH_SHORT).show();
        })), margen(0, 8));
        col.addView(boton("Restablecer todo", v -> confirmar("¿Borrar todos los ajustes? Tus temas guardados, portapapeles y palabras aprendidas se conservan.", () -> {
            String temas = prefs.getString("misTemas", null), clips = prefs.getString("clips", null);
            String aw = prefs.getString("aprende_w", null), ab = prefs.getString("aprende_b", null); String at = prefs.getString("aprende_t", null);
            SharedPreferences.Editor e = prefs.edit().clear();
            if (temas != null) e.putString("misTemas", temas);
            if (clips != null) e.putString("clips", clips);
            if (aw != null) e.putString("aprende_w", aw);
            if (ab != null) e.putString("aprende_b", ab);
            if (at != null) e.putString("aprende_t", at);
            e.apply();
            ed = Estilo.actual(prefs); refrescar(); Toast.makeText(this, "Listo", Toast.LENGTH_SHORT).show();
        })), margen(0, 8));
    }

    // ================= estado y vista previa =================
    private void guardar() { ed.guardar(prefs); refrescar(); }
    private void refrescar() { vista.recargar(); }

    private void pintarFondoPrueba() {
        int[][] f = {{Color.WHITE, Color.rgb(236, 229, 221)}, {Color.rgb(18, 18, 20), Color.rgb(30, 30, 34)}, {Color.rgb(255, 120, 150), Color.rgb(90, 120, 255)}};
        marcoVista.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, f[fondoPrueba]));
    }

    private static int oscurecer(int c, float k) {
        return Color.argb(Color.alpha(c), (int) (Color.red(c) * k), (int) (Color.green(c) * k), (int) (Color.blue(c) * k));
    }

    // ================= controles =================
    private interface Sel { int get(); }
    private interface Fijar { void set(int v); }

    private View chips(final String[] nombres, final Sel actual, final Fijar alElegir) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        final LinearLayout fila = new LinearLayout(this);
        hs.addView(fila);
        final Runnable pintar = () -> {
            for (int i = 0; i < fila.getChildCount(); i++) {
                boolean on = i == actual.get();
                TextView c = (TextView) fila.getChildAt(i);
                GradientDrawable d = caja(on ? Color.argb(215, 255, 255, 255) : Color.argb(30, 255, 255, 255), 20);
                d.setStroke((int) dp, Color.argb(70, 255, 255, 255));
                c.setBackground(d);
                c.setTextColor(on ? Color.rgb(30, 26, 36) : Color.WHITE);
            }
        };
        for (int i = 0; i < nombres.length; i++) {
            final int idx = i;
            TextView c = texto(nombres[i], 14, true);
            c.setPadding((int) (16 * dp), (int) (9 * dp), (int) (16 * dp), (int) (9 * dp));
            c.setOnClickListener(v -> { alElegir.set(idx); pintar.run(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = (int) (8 * dp);
            fila.addView(c, lp);
        }
        pintar.run();
        return hs;
    }

    private View deslizador(final String nombre, final int min, int max, final String unidad, final Num n) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final TextView t = etiqueta(nombre + ": " + n.get() + unidad);
        box.addView(t);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, n.get() - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean u) {
                if (!u) return;
                n.set(v + min); t.setText(nombre + ": " + (v + min) + unidad); guardar();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(sb);
        box.setPadding(0, 0, 0, (int) (6 * dp));
        return box;
    }

    private View deslizadorPref(String nombre, final String clave, int def, final int min, int max) {
        return deslizador(nombre, min, max, "", new Num() {
            public int get() { return prefs.getInt(clave, def); }
            public void set(int v) { prefs.edit().putInt(clave, v).apply(); }
        });
    }

    private Switch interruptor(String s, final Bool b) {
        Switch sw = baseSwitch(s);
        sw.setChecked(b.get());
        sw.setOnCheckedChangeListener((v, on) -> { b.set(on); guardar(); });
        return sw;
    }

    private Switch interruptorPref(String s, final String clave, boolean def) {
        Switch sw = baseSwitch(s);
        sw.setChecked(prefs.getBoolean(clave, def));
        sw.setOnCheckedChangeListener((v, on) -> { prefs.edit().putBoolean(clave, on).apply(); refrescar(); });
        return sw;
    }

    private Switch baseSwitch(String s) {
        Switch sw = new Switch(this);
        sw.setText(s);
        sw.setTextColor(Color.WHITE);
        sw.setTextSize(15);
        sw.setMinHeight((int) (46 * dp));
        return sw;
    }

    /** Fila con muestra de color; al tocarla abre un selector (paleta + tono/saturación/brillo/transparencia). */
    private void selectorColor(final String nombre, final Num n, final boolean conAlfa) {
        final LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, (int) (6 * dp), 0, (int) (6 * dp));
        f.addView(texto(nombre, 15, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final View muestra = new View(this);
        final Runnable pintar = () -> {
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(n.get());
            d.setStroke((int) (1.5f * dp), Color.argb(120, 255, 255, 255));
            muestra.setBackground(d);
        };
        pintar.run();
        f.addView(muestra, new LinearLayout.LayoutParams((int) (34 * dp), (int) (34 * dp)));
        f.setOnClickListener(v -> dialogoColor(nombre, n, conAlfa, pintar));
        col.addView(f);
    }

    private void dialogoColor(String nombre, final Num n, boolean conAlfa, final Runnable alCambiar) {
        final int original = n.get();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (20 * dp);
        box.setPadding(p, p / 2, p, 0);
        box.setBackgroundColor(Color.rgb(30, 28, 36));
        final View muestra = new View(this);
        box.addView(muestra, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (44 * dp)));
        final float[] hsv = new float[3];
        Color.colorToHSV(original, hsv);
        final int[] alfa = {Color.alpha(original)};
        final SeekBar[] barras = new SeekBar[4];
        final Runnable aplicar = () -> {
            int c = Color.HSVToColor(alfa[0], hsv);
            n.set(c); ed.adaptativo = false; ed.dinamico = false; guardar(); alCambiar.run();
            GradientDrawable d = caja(c, 12);
            d.setStroke((int) dp, Color.argb(90, 255, 255, 255));
            muestra.setBackground(d);
        };
        LinearLayout pal = new LinearLayout(this);
        for (final int c : PALETA) {
            View v = new View(this);
            GradientDrawable d = new GradientDrawable(); d.setShape(GradientDrawable.OVAL); d.setColor(c);
            d.setStroke((int) dp, Color.argb(90, 255, 255, 255));
            v.setBackground(d);
            v.setOnClickListener(x -> {
                Color.colorToHSV(c, hsv);
                barras[0].setProgress((int) hsv[0]); barras[1].setProgress((int) (hsv[1] * 100)); barras[2].setProgress((int) (hsv[2] * 100));
                aplicar.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (26 * dp), 1f);
            lp.setMargins((int) (2 * dp), (int) (10 * dp), (int) (2 * dp), (int) (6 * dp));
            pal.addView(v, lp);
        }
        box.addView(pal);
        String[] nombres = {"Tono", "Saturación", "Brillo", "Opacidad"};
        int[] maxs = {359, 100, 100, 255};
        int[] vals = {(int) hsv[0], (int) (hsv[1] * 100), (int) (hsv[2] * 100), alfa[0]};
        for (int i = 0; i < (conAlfa ? 4 : 3); i++) {
            final int k = i;
            box.addView(etiqueta(nombres[i]));
            SeekBar sb = new SeekBar(this);
            sb.setMax(maxs[i]); sb.setProgress(vals[i]);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int v, boolean u) {
                    if (!u) return;
                    if (k == 0) hsv[0] = v; else if (k == 1) hsv[1] = v / 100f; else if (k == 2) hsv[2] = v / 100f; else alfa[0] = v;
                    aplicar.run();
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {}
            });
            barras[i] = sb;
            box.addView(sb);
        }
        if (!conAlfa) barras[3] = new SeekBar(this);
        GradientDrawable d0 = caja(original, 12);
        muestra.setBackground(d0);
        new AlertDialog.Builder(this).setTitle(nombre).setView(box)
            .setPositiveButton("Listo", null)
            .setNegativeButton("Deshacer", (d, i) -> { n.set(original); guardar(); alCambiar.run(); })
            .show();
    }

    private interface Mover { void mover(int d); }

    private View filaEditable(String titulo, String sub, int idx, int total, final Mover m, final Runnable borrar) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setBackground(caja(Color.argb(26, 255, 255, 255), 14));
        f.setPadding((int) (12 * dp), (int) (6 * dp), (int) (4 * dp), (int) (6 * dp));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        TextView t = texto(titulo, 15, true);
        t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
        tx.addView(t);
        if (sub != null) { TextView s = texto(sub, 12, false); s.setAlpha(.6f); s.setSingleLine(true); s.setEllipsize(TextUtils.TruncateAt.END); tx.addView(s); }
        f.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (idx > 0) f.addView(mini("↑", v -> m.mover(-1)));
        if (idx < total - 1) f.addView(mini("↓", v -> m.mover(1)));
        f.addView(mini("✕", v -> borrar.run()));
        return f;
    }

    private static <T> void mover(List<T> l, int i, int d) {
        int j = i + d;
        if (j < 0 || j >= l.size()) return;
        T x = l.get(i); l.set(i, l.get(j)); l.set(j, x);
    }

    private static String nombreAccion(String id) {
        for (String[] a : Datos.ACCIONES) if (a[0].equals(id)) return a[1];
        return id;
    }

    private interface AlTexto { void listo(String s); }

    private void pedirTexto(String titulo, String inicial, final AlTexto cb) {
        final EditText e = new EditText(this);
        e.setText(inicial);
        e.setSelection(e.getText().length());
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        FrameLayout fl = new FrameLayout(this);
        int p = (int) (20 * dp);
        fl.setPadding(p, p / 2, p, 0);
        fl.addView(e);
        new AlertDialog.Builder(this).setTitle(titulo).setView(fl)
            .setPositiveButton("Guardar", (d, i) -> { String s = e.getText().toString().trim(); if (!s.isEmpty()) cb.listo(s); })
            .setNegativeButton("Cancelar", null).show();
    }

    private void confirmar(String msg, Runnable si) {
        new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("Sí", (d, i) -> si.run()).setNegativeButton("No", null).show();
    }

    private void nota(String s) {
        TextView t = texto(s, 12, false);
        t.setAlpha(.6f);
        col.addView(t, margen(4, 10));
    }

    private EditText campo(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.argb(110, 255, 255, 255));
        GradientDrawable c = caja(Color.argb(22, 255, 255, 255), 16);
        c.setStroke((int) dp, Color.argb(50, 255, 255, 255));
        e.setBackground(c);
        int p = (int) (14 * dp);
        e.setPadding(p, p, p, p);
        return e;
    }

    private GradientDrawable caja(int color, int radio) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radio * dp);
        return d;
    }

    private TextView texto(String s, int sp, boolean negrita) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        if (negrita) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView titulo(String s) {
        TextView t = texto(s.toUpperCase(), 12, true);
        t.setLetterSpacing(.12f);
        t.setAlpha(.6f);
        t.setPadding(0, 0, 0, (int) (10 * dp));
        return t;
    }

    private TextView etiqueta(String s) {
        TextView t = texto(s, 14, false);
        t.setAlpha(.85f);
        t.setPadding(0, 0, 0, (int) (4 * dp));
        return t;
    }

    private TextView mini(String s, View.OnClickListener l) {
        TextView t = texto(s, 13, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding((int) (10 * dp), (int) (8 * dp), (int) (10 * dp), (int) (8 * dp));
        t.setBackground(caja(Color.argb(34, 255, 255, 255), 14));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) (4 * dp);
        t.setLayoutParams(lp);
        return t;
    }

    private Button boton(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15);
        GradientDrawable d = caja(Color.argb(40, 255, 255, 255), 26);
        d.setStroke((int) dp, Color.argb(70, 255, 255, 255));
        b.setBackground(d);
        b.setStateListAnimator(null);
        b.setMinHeight((int) (50 * dp));
        b.setPadding((int) (14 * dp), 0, (int) (14 * dp), 0);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams margen(int arriba, int abajo) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (arriba * dp);
        lp.bottomMargin = (int) (abajo * dp);
        return lp;
    }
}
