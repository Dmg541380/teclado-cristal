package com.cristal.teclado;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Texto predictivo y corrector en español: completa palabras, adivina la siguiente,
 *  corrige errores de escritura y tildes, y aprende de lo que escribes (solo en el teléfono). */
final class Predictor {

    private static final Pattern PARCIAL = Pattern.compile("([\\p{L}]+)$");
    private static final Pattern INICIO_FRASE = Pattern.compile("(^|[.!?¡¿\\n]\\s*)$");
    private static final int MAX_APRENDIDO = 4000;
    private static final HashSet<String> BLOQUEO = new HashSet<>(Arrays.asList(
        "maricón", "maricones", "marica", "maricas", "puto", "putos", "zorra", "perra", "perras", "mierda", "joder", "coño", "verga"));

    // Diccionario (se carga de assets/palabras.txt en segundo plano)
    private volatile String[] pal = new String[0];
    private volatile String[] nor = new String[0];
    private volatile HashMap<String, Integer> rank = new HashMap<>();
    private volatile HashMap<String, String> porNormal = new HashMap<>();
    /** Palabras válidas del español (incluye las poco comunes): se usan para no "corregir" palabras que sí existen.
     *  Compactas (Validas), así que se cargan también en los modos Ahorro y Mínimo. */
    private volatile Validas validas = Validas.VACIA;
    /** Índices de palabras por sus primeras 1 y 2 letras: así no se recorre todo el diccionario en cada tecla. */
    private volatile HashMap<String, int[]> ind1 = new HashMap<>(), ind2 = new HashMap<>();
    private final HashMap<String, String[]> siguientes = new HashMap<>();
    private final SharedPreferences prefs;
    /** Lo aprendido (palabras, pares y tríadas). Mapas concurrentes: el hilo de sugerencias los lee
     *  mientras el hilo principal aprende, sin candados ni esperas (v2.9). */
    private volatile ConcurrentHashMap<String, Integer> lw = new ConcurrentHashMap<>(), lb = new ConcurrentHashMap<>(), lt = new ConcurrentHashMap<>();
    /** Palabra aprendida -> sin tildes. Se calcula una sola vez por palabra (antes se recalculaba en cada letra). */
    private final ConcurrentHashMap<String, String> normAprendidas = new ConcurrentHashMap<>();
    /** Versión de lo aprendido que hay en memoria: solo se vuelve a leer del disco si Ajustes lo cambió. */
    private int verCargada = -1;
    static final String VER = "aprendeVer";
    /** Palabras escritas hace poco: llevan el hilo de la conversación y suben en las sugerencias. */
    private final CopyOnWriteArrayList<String> recientes = new CopyOnWriteArrayList<>();
    /** Última corrección calculada (la reutiliza la barra espaciadora si las sugerencias ya la hicieron). */
    private volatile String[] ultCorr;
    private final ExecutorService hiloGuardar = Executors.newSingleThreadExecutor();

    // Posición de cada letra en el teclado, para saber qué teclas están al lado (tabla por letra, sin objetos)
    private static final float[] POSX = new float[256], POSY = new float[256];
    static {
        Arrays.fill(POSX, Float.NaN);
        String[] filas = {"qwertyuiop", "asdfghjklñ", "zxcvbnm"};
        float[] desfase = {0f, 0f, 1.5f};
        for (int f = 0; f < 3; f++) for (int i = 0; i < filas[f].length(); i++) { char c = filas[f].charAt(i); POSX[c] = i + desfase[f]; POSY[c] = f; }
    }

    private Context appCtx;
    private int limiteCargado = -1;

    /** Palabras del diccionario grande que se cargan según el modo de memoria: 0 normal, 1 ahorro, 2 mínimo. */
    static int limitePalabras(SharedPreferences p) {
        int m = p.getInt("ramModo", 0);
        return m == 0 ? Integer.MAX_VALUE : m == 1 ? 12000 : 0;
    }

    /** Si el usuario cambió el modo de memoria, vuelve a cargar el diccionario con el nuevo tamaño. */
    void ajustarMemoria() {
        final int lim = limitePalabras(prefs);
        if (lim == limiteCargado || appCtx == null) return;
        limiteCargado = lim;
        new Thread(() -> construir(appCtx, true), "diccionario").start();
    }

    Predictor(final Context ctx, SharedPreferences prefs) {
        this.prefs = prefs;
        this.appCtx = ctx.getApplicationContext();
        this.limiteCargado = limitePalabras(prefs);
        for (String par : Diccionario.SIGUIENTES.split("\\|")) {
            int c = par.indexOf(':');
            if (c >= 0) siguientes.put(par.substring(0, c), par.substring(c + 1).split(","));
        }
        cargar();
        construir(ctx, false);
        new Thread(() -> construir(ctx, true), "diccionario").start();
    }

    /** Une el diccionario grande (frecuencia de uso) con las palabras latinas propias. */
    private void construir(Context ctx, boolean completo) {
        List<String> lista = new ArrayList<>();
        HashMap<String, Integer> rk = new HashMap<>();
        final int lim = limitePalabras(prefs);
        if (completo && lim > 0) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(ctx.getAssets().open("palabras.txt"), StandardCharsets.UTF_8))) {
                String l;
                while (lista.size() < lim && (l = br.readLine()) != null) {
                    l = l.trim();
                    if (!l.isEmpty() && !rk.containsKey(l)) { rk.put(l, lista.size()); lista.add(l); }
                }
            } catch (Exception ignored) {}
        }
        if (completo && validas.tamano() == 0) {
            try (java.io.InputStream in = ctx.getAssets().open("validas.txt")) { validas = Validas.leer(in); } catch (Exception ignored) {}
        }
        String[] propias = Diccionario.PALABRAS.trim().split("\\s+");
        for (int i = 0; i < propias.length; i++) {
            String w = propias[i];
            int r = i * 2;
            Integer prev = rk.get(w);
            if (prev == null) { rk.put(w, r); lista.add(w); }
            else if (r < prev) rk.put(w, r);
        }
        String[] p = lista.toArray(new String[0]);
        String[] n = new String[p.length];
        HashMap<String, String> pn = new HashMap<>();
        for (int i = 0; i < p.length; i++) {
            n[i] = norm(p[i]);
            String cur = pn.get(n[i]);
            if (cur == null || rk.get(p[i]) < rk.get(cur)) pn.put(n[i], p[i]);
        }
        HashMap<String, java.util.ArrayList<Integer>> t1 = new HashMap<>(), t2 = new HashMap<>();
        for (int i = 0; i < n.length; i++) {
            String w = n[i];
            if (w.isEmpty()) continue;
            String k1 = w.substring(0, 1);
            java.util.ArrayList<Integer> l1 = t1.get(k1); if (l1 == null) { l1 = new java.util.ArrayList<>(); t1.put(k1, l1); } l1.add(i);
            if (w.length() >= 2) {
                String k2 = w.substring(0, 2);
                java.util.ArrayList<Integer> l2 = t2.get(k2); if (l2 == null) { l2 = new java.util.ArrayList<>(); t2.put(k2, l2); } l2.add(i);
            }
        }
        HashMap<String, int[]> i1 = new HashMap<>(), i2 = new HashMap<>();
        for (java.util.Map.Entry<String, java.util.ArrayList<Integer>> en : t1.entrySet()) { int[] a = new int[en.getValue().size()]; for (int k = 0; k < a.length; k++) a[k] = en.getValue().get(k); i1.put(en.getKey(), a); }
        for (java.util.Map.Entry<String, java.util.ArrayList<Integer>> en : t2.entrySet()) { int[] a = new int[en.getValue().size()]; for (int k = 0; k < a.length; k++) a[k] = en.getValue().get(k); i2.put(en.getKey(), a); }
        ind1 = i1; ind2 = i2;
        rank = rk; porNormal = pn; nor = n; pal = p;
        ultCorr = null;
    }

    /** Posiciones del diccionario que empiezan con las primeras letras de np (o todas si aún no se cargó el índice). */
    private int[] candidatos(String np, int largo) {
        int[] r = null;
        if (np.length() >= 2) r = ind2.get(np.substring(0, 2)); else if (np.length() == 1) r = ind1.get(np);
        if (r != null) return r;
        if (!ind1.isEmpty() && np.length() >= 1) return new int[0];
        int[] todo = new int[largo]; for (int i = 0; i < largo; i++) todo[i] = i; return todo;
    }

    static String norm(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    /** Lee lo aprendido del disco solo la primera vez o si Ajustes lo cambió (antes se leía cada vez que aparecía el teclado). */
    void cargar() {
        int v = prefs.getInt(VER, 0);
        if (v == verCargada) return;
        verCargada = v;
        lw = leer(prefs.getString("aprende_w", "{}"));
        lb = leer(prefs.getString("aprende_b", "{}"));
        lt = leer(prefs.getString("aprende_t", "{}"));
        normAprendidas.clear();
        ultCorr = null;
    }

    private static ConcurrentHashMap<String, Integer> leer(String json) {
        ConcurrentHashMap<String, Integer> m = new ConcurrentHashMap<>();
        try {
            JSONObject o = new JSONObject(json);
            Iterator<String> it = o.keys();
            while (it.hasNext()) { String k = it.next(); m.put(k, o.optInt(k)); }
        } catch (Exception ignored) {}
        return m;
    }

    private static JSONObject aJson(Map<String, Integer> m) {
        JSONObject o = new JSONObject();
        try { for (Map.Entry<String, Integer> e : m.entrySet()) o.put(e.getKey(), (int) e.getValue()); } catch (Exception ignored) {}
        return o;
    }

    private static int n(Map<String, Integer> m, String k) { Integer v = m.get(k); return v == null ? 0 : v; }

    /** Avisa al teclado que Ajustes cambió lo aprendido, para que lo vuelva a leer al aparecer. */
    private static void cambiado(SharedPreferences.Editor e, SharedPreferences prefs) { e.putInt(VER, prefs.getInt(VER, 0) + 1); }

    static void borrarAprendido(SharedPreferences prefs) {
        SharedPreferences.Editor e = prefs.edit().remove("aprende_t").remove("aprende_w").remove("aprende_b");
        cambiado(e, prefs); e.apply();
    }

    /** Diccionario personal: agrega una palabra para que se sugiera y nunca se corrija. */
    static boolean agregarPalabra(SharedPreferences prefs, String w) {
        w = w == null ? "" : w.trim().toLowerCase(Locale.ROOT);
        if (!w.matches("[\\p{L}]{1,30}")) return false;
        try {
            JSONObject o = new JSONObject(prefs.getString("aprende_w", "{}"));
            o.put(w, Math.max(o.optInt(w), 0) + 8);
            SharedPreferences.Editor e = prefs.edit().putString("aprende_w", o.toString());
            cambiado(e, prefs); e.apply();
            return true;
        } catch (Exception e) { return false; }
    }

    /** Palabras aprendidas, de la más usada a la menos usada. */
    static List<String> aprendidas(SharedPreferences prefs) {
        List<String> out = new ArrayList<>();
        try {
            final JSONObject o = new JSONObject(prefs.getString("aprende_w", "{}"));
            Iterator<String> it = o.keys();
            while (it.hasNext()) out.add(it.next());
            Collections.sort(out, (a, b) -> o.optInt(b) - o.optInt(a));
        } catch (Exception ignored) {}
        return out;
    }

    static void quitarPalabras(SharedPreferences prefs, List<String> ws) {
        try {
            JSONObject o = new JSONObject(prefs.getString("aprende_w", "{}"));
            JSONObject b = new JSONObject(prefs.getString("aprende_b", "{}"));
            for (String w : ws) {
                o.remove(w);
                List<String> fuera = new ArrayList<>();
                Iterator<String> it = b.keys();
                while (it.hasNext()) { String k = it.next(); if (k.startsWith(w + " ") || k.endsWith(" " + w)) fuera.add(k); }
                for (String k : fuera) b.remove(k);
            }
            JSONObject t = new JSONObject(prefs.getString("aprende_t", "{}"));
            for (String w : ws) {
                List<String> fuera = new ArrayList<>();
                Iterator<String> it = t.keys();
                while (it.hasNext()) { String k = it.next(); if ((" " + k + " ").contains(" " + w + " ")) fuera.add(k); }
                for (String k : fuera) t.remove(k);
            }
            SharedPreferences.Editor e = prefs.edit().putString("aprende_w", o.toString()).putString("aprende_b", b.toString()).putString("aprende_t", t.toString());
            cambiado(e, prefs); e.apply();
        } catch (Exception ignored) {}
    }

    boolean conocida(String w) {
        String l = w.toLowerCase(Locale.ROOT);
        return rank.containsKey(l) || n(lw, l) >= 2 || validas.contiene(l);
    }

    /** El usuario quiere esa palabra tal cual (deshizo una corrección): no se vuelve a cambiar. */
    void conservar(String w) {
        if (w == null) return;
        String l = w.toLowerCase(Locale.ROOT);
        if (!l.matches("[\\p{L}]{1,30}")) return;
        lw.put(l, Math.max(2, n(lw, l) + 2));
        ultCorr = null;
        programarGuardado();
    }

    void aprender(String prev, String w) { aprender(null, prev, w); }

    /** Aprende la palabra, el par (prev → w) y la tríada (prev2 → prev → w) y la recuerda como reciente. */
    void aprender(String prev2, String prev, String w) {
        if (w == null) return;
        String l = w.toLowerCase(Locale.ROOT);
        if (!l.matches("[\\p{L}]{1,30}")) return;
        try {
            if (lw.containsKey(l) || lw.size() < MAX_APRENDIDO) lw.merge(l, 1, Integer::sum);
            if (prev != null && !prev.isEmpty()) {
                String k = prev.toLowerCase(Locale.ROOT) + " " + l;
                if (lb.containsKey(k) || lb.size() < MAX_APRENDIDO) lb.merge(k, 1, Integer::sum);
            }
            if (prev2 != null && !prev2.isEmpty() && prev != null && !prev.isEmpty()) {
                String k3 = prev2.toLowerCase(Locale.ROOT) + " " + prev.toLowerCase(Locale.ROOT) + " " + l;
                if (lt.containsKey(k3) || lt.size() < MAX_APRENDIDO) lt.merge(k3, 1, Integer::sum);
            }
            recientes.remove(l); recientes.add(0, l);
            while (recientes.size() > 40) recientes.remove(recientes.size() - 1);
            ultCorr = null;
            programarGuardado();
        } catch (Exception ignored) {}
    }

    private final android.os.Handler hGuardar = new android.os.Handler(android.os.Looper.getMainLooper());
    /** Convierte lo aprendido a texto y lo guarda en un hilo aparte (antes se hacía en el hilo que dibuja el teclado). */
    private final Runnable guardarAhora = new Runnable() {
        @Override public void run() {
            final Map<String, Integer> w = lw, b = lb, t = lt;
            try {
                hiloGuardar.execute(() -> {
                    try { prefs.edit().putString("aprende_w", aJson(w).toString()).putString("aprende_b", aJson(b).toString()).putString("aprende_t", aJson(t).toString()).apply(); }
                    catch (Exception ignored) {}
                });
            } catch (Exception ignored) {}
        }
    };
    /** Lo aprendido se guarda 2 segundos después de la última palabra (así no se escribe a disco en cada espacio). */
    private void programarGuardado() { hGuardar.removeCallbacks(guardarAhora); hGuardar.postDelayed(guardarAhora, 2000); }
    /** Guarda de inmediato (al cerrar el teclado). */
    void guardarYa() { hGuardar.removeCallbacks(guardarAhora); guardarAhora.run(); }

    /** La palabra anterior a la anterior: en "voy a la tienda", con parcial "" → "la"→ prev2 = "a". */
    static String palabraAntesDeAnterior(String antes, String parcial) {
        String b = antes.substring(0, antes.length() - parcial.length());
        int i = b.length();
        while (i > 0 && b.charAt(i - 1) == ' ') i--;
        String p1 = parcial(b.substring(0, i));
        if (p1.isEmpty()) return "";
        int j = i - p1.length();
        while (j > 0 && b.charAt(j - 1) == ' ') j--;
        return parcial(b.substring(0, j));
    }

    private double puntaje(String w, String prev, String prev2) {
        Integer r = rank.get(w);
        double s = r != null ? 1200.0 / (r + 12) : 2;
        s += n(lw, w) * 40;
        if (prev != null && !prev.isEmpty()) {
            String p = prev.toLowerCase(Locale.ROOT);
            String[] nx = siguientes.get(p);
            if (nx != null) for (int i = 0; i < nx.length; i++) if (nx[i].equals(w)) { s += 400 - i * 30; break; }
            s += n(lb, p + " " + w) * 150;
            if (prev2 != null && !prev2.isEmpty()) s += n(lt, prev2.toLowerCase(Locale.ROOT) + " " + p + " " + w) * 420;
        }
        if (recientes.contains(w)) s += 160;
        return s;
    }

    static String igualarMayus(String src, String w) {
        if (w.isEmpty() || src.isEmpty()) return w;
        char c = src.charAt(0);
        if (Character.isUpperCase(c)) {
            if (src.length() > 1 && src.equals(src.toUpperCase(Locale.ROOT))) return w.toUpperCase(Locale.ROOT);
            return Character.toUpperCase(w.charAt(0)) + w.substring(1);
        }
        return w;
    }

    static String parcial(String antes) {
        Matcher m = PARCIAL.matcher(antes);
        return m.find() ? m.group(1) : "";
    }

    static String palabraAnterior(String antes, String parcial) {
        String b = antes.substring(0, antes.length() - parcial.length());
        int i = b.length();
        while (i > 0 && b.charAt(i - 1) == ' ') i--;
        return parcial(b.substring(0, i));
    }

    static boolean inicioFrase(String antes) {
        return INICIO_FRASE.matcher(antes).find();
    }

    /** 3 sugerencias [izquierda, centro (mejor), derecha]. literal[0]=true si la izquierda es lo escrito tal cual. */
    String[] predecir(String antes, boolean[] literal) {
        literal[0] = false;
        String par = parcial(antes);
        String prev = palabraAnterior(antes, par);
        String base = antes.substring(0, antes.length() - par.length());
        boolean inicio = inicioFrase(base);
        final String prev2 = palabraAntesDeAnterior(antes, par);

        if (par.isEmpty()) {
            LinkedHashSet<String> lista = new LinkedHashSet<>();
            String p = prev.toLowerCase(Locale.ROOT);
            if (!p.isEmpty()) {
                if (!prev2.isEmpty()) {
                    String pre3 = prev2.toLowerCase(Locale.ROOT) + " " + p + " ";
                    List<String[]> tri = new ArrayList<>();
                    for (Map.Entry<String, Integer> en : lt.entrySet()) { String k = en.getKey(); if (k.startsWith(pre3)) tri.add(new String[]{k.substring(pre3.length()), String.valueOf(en.getValue())}); }
                    Collections.sort(tri, (a, b) -> Integer.parseInt(b[1]) - Integer.parseInt(a[1]));
                    for (String[] a : tri) lista.add(a[0]);
                }
                List<String[]> apr = new ArrayList<>();
                String pe = p + " ";
                for (Map.Entry<String, Integer> en : lb.entrySet()) {
                    String k = en.getKey();
                    if (k.startsWith(pe)) apr.add(new String[]{k.substring(pe.length()), String.valueOf(en.getValue())});
                }
                Collections.sort(apr, (a, b) -> Integer.parseInt(b[1]) - Integer.parseInt(a[1]));
                for (String[] a : apr) lista.add(a[0]);
                String[] nx = siguientes.get(p);
                if (nx != null) for (String n : nx) lista.add(n.toLowerCase(Locale.ROOT));
            }
            String[] rel = inicio ? siguientes.get("") : new String[]{"que", "de", "la", "me", "te"};
            if (rel != null) for (String n : rel) lista.add(n.toLowerCase(Locale.ROOT));
            List<String> l = new ArrayList<>(lista);
            String[] out = new String[3];
            int[] orden = {1, 0, 2};
            for (int i = 0; i < 3; i++) {
                String w = orden[i] < l.size() ? l.get(orden[i]) : "";
                if (inicio && !w.isEmpty()) w = Character.toUpperCase(w.charAt(0)) + w.substring(1);
                out[i] = w;
            }
            return out;
        }

        final String np = norm(par);
        String[] p = pal, n = nor;
        // las 3 mejores que empiezan igual
        String[] top = new String[3]; double[] ts = {-1, -1, -1};
        for (int i : candidatos(np, Math.min(p.length, n.length))) {
            if (i >= p.length || i >= n.length || !n[i].startsWith(np) || BLOQUEO.contains(p[i])) continue;
            meter(top, ts, p[i], puntaje(p[i], prev, prev2) + (n[i].equals(np) ? 250 : 0));
        }
        HashMap<String, Integer> rkA = rank;
        for (String w : lw.keySet()) {
            if (rkA.containsKey(w)) continue;
            String nw = normAprendidas.get(w);
            if (nw == null) { nw = norm(w); normAprendidas.put(w, nw); }
            if (nw.startsWith(np)) meter(top, ts, w, puntaje(w, prev, prev2) + (nw.equals(np) ? 250 : 0));
        }
        // letras cambiadas o de más al escribir ("hlaa" → "hola"): completar tolerando errores en lo ya escrito
        if (np.length() >= 3 && ts[2] < 0) {
            int[] mismaInicial = ind1.get(np.substring(0, 1));
            if (mismaInicial == null) mismaInicial = new int[0];
            for (int i : mismaInicial) {
                if (i >= p.length || i >= n.length) continue;
                String c = n[i];
                if (c.length() < np.length() || n[i].startsWith(np) || BLOQUEO.contains(p[i])) continue;
                String cabeza = c.substring(0, Math.min(c.length(), np.length()));
                if (distancia(np, cabeza, .7) <= .7) meter(top, ts, p[i], puntaje(p[i], prev, prev2) - 150);
            }
        }
        // si no hay nada que empiece igual, ofrecer la corrección
        if (top[0] == null) { String fix = corregir(par, prev, prev2); if (fix != null) top[0] = fix.toLowerCase(Locale.ROOT); }
        List<String> u = new ArrayList<>();
        for (String w : top) if (w != null) { String m = igualarMayus(par, w); if (!m.equals(par) && !u.contains(m)) u.add(m); }
        String mejor = u.size() > 0 ? u.get(0) : par;
        String segunda = u.size() > 1 ? u.get(1) : "";
        String izq;
        if (conocida(par)) izq = u.size() > 2 ? u.get(2) : par;
        else { izq = par; literal[0] = true; }
        return new String[]{izq, mejor, segunda};
    }

    private static void meter(String[] top, double[] ts, String w, double s) {
        for (String t : top) if (w.equals(t)) return;
        for (int i = 0; i < 3; i++) {
            if (s > ts[i]) {
                for (int j = 2; j > i; j--) { top[j] = top[j - 1]; ts[j] = ts[j - 1]; }
                top[i] = w; ts[i] = s; return;
            }
        }
    }

    /** Corrige errores de escritura y tildes: "qie" -> "que", "manana" -> "mañana", "cumpleanos" -> "cumpleaños".
     *  Devuelve null si la palabra existe o no hay una corrección confiable. */
    String corregir(String w) { return corregir(w, "", ""); }

    /** Solo corrige cuando está casi seguro: una sola candidata clara (con el contexto de las palabras anteriores).
     *  Si la palabra es desconocida y no hay una candidata evidente (nombres, jerga, marcas), se deja tal cual. */
    String corregir(String w, String prev, String prev2) {
        if (w.isEmpty()) return null;
        String[] uc = ultCorr;
        if (uc != null && uc[0].equals(w) && uc[1].equals(prev == null ? "" : prev) && uc[2].equals(prev2 == null ? "" : prev2)) return uc[3];
        String r = corregirCalc(w, prev, prev2);
        ultCorr = new String[]{w, prev == null ? "" : prev, prev2 == null ? "" : prev2, r};
        return r;
    }

    private String corregirCalc(String w, String prev, String prev2) {
        if (conocida(w)) return null;
        for (int i = 0; i < w.length(); i++) if (!Character.isLetter(w.charAt(i))) return null;
        String l = w.toLowerCase(Locale.ROOT);
        String nl = norm(l);
        String acento = porNormal.get(nl);
        if (acento != null && !BLOQUEO.contains(acento)) return igualarMayus(w, acento);
        if (nl.length() < 3) return null;
        boolean mayus = Character.isUpperCase(w.charAt(0));
        if (w.length() > 1 && !w.equals(w.toUpperCase(Locale.ROOT)) && !w.substring(1).equals(w.substring(1).toLowerCase(Locale.ROOT))) return null;
        double max = nl.length() <= 4 ? 1.0 : nl.length() <= 7 ? 1.0 : 1.3;
        if (mayus) max = Math.min(max, .7);
        String[] p = pal, n = nor;
        HashMap<String, Integer> rk = rank;
        String mejor = null; double mejorS = Double.MAX_VALUE, mejorD = 0, segS = Double.MAX_VALUE;
        for (int i = 0; i < p.length; i++) {
            String c = n[i];
            if (Math.abs(c.length() - nl.length()) > 1 || BLOQUEO.contains(p[i])) continue;
            double d = distancia(nl, c, max);
            if (d > max) continue;
            Integer r = rk.get(p[i]);
            if (d > .7 && (r == null || r > 8000)) continue; // cambios grandes solo hacia palabras muy comunes
            double s = d * 10 + Math.log((r == null ? 40000 : r) + 10) * 1.2 - Math.min(puntaje(p[i], prev, prev2), 900) / 80.0;
            if (s < mejorS) { segS = mejorS; mejorS = s; mejor = p[i]; mejorD = d; }
            else if (s < segS) segS = s;
        }
        if (mejor == null) return null;
        if (segS - mejorS < .9) return null; // dudosa: mejor no tocarla
        return igualarMayus(w, mejor);
    }

    // ---------- escritura deslizante ----------
    private static float[][] remuestrear(float[] xs, float[] ys, int n, int r) {
        float[] cum = new float[n];
        for (int i = 1; i < n; i++) cum[i] = cum[i - 1] + (float) Math.hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]);
        float total = cum[n - 1];
        if (total <= 0) return null;
        float[][] o = new float[3][];
        o[0] = new float[r]; o[1] = new float[r]; o[2] = new float[]{total};
        int seg = 1;
        for (int k = 0; k < r; k++) {
            float t = total * k / (r - 1);
            while (seg < n - 1 && cum[seg] < t) seg++;
            float a = cum[seg - 1], b = cum[seg];
            float f = b > a ? (t - a) / (b - a) : 0;
            o[0][k] = xs[seg - 1] + (xs[seg] - xs[seg - 1]) * f;
            o[1][k] = ys[seg - 1] + (ys[seg] - ys[seg - 1]) * f;
        }
        return o;
    }

    private static HashSet<Character> cercanas(HashMap<Character, float[]> cs, float x, float y, float radio) {
        HashSet<Character> r = new HashSet<>();
        char mejor = 0; double md = Double.MAX_VALUE;
        for (java.util.Map.Entry<Character, float[]> e : cs.entrySet()) {
            double d = Math.hypot(e.getValue()[0] - x, e.getValue()[1] - y);
            if (d < md) { md = d; mejor = e.getKey(); }
            if (d <= radio) r.add(e.getKey());
        }
        if (mejor != 0) r.add(mejor);
        return r;
    }

    private static String letrasTecla(String w) {
        String l = w.toLowerCase(Locale.ROOT).replace('ñ', '\u0001');
        return Normalizer.normalize(l, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('\u0001', 'ñ');
    }

    /** Palabras que mejor siguen la ruta del dedo sobre las teclas (hasta 3, la mejor primero). null si no hay ninguna. */
    String[] deslizar(HashMap<Character, float[]> cs, float[] xs, float[] ys, int n, String prev, String prev2) {
        if (n < 3 || cs.size() < 20) return null;
        float[] q = cs.get('q'), w = cs.get('w');
        float pitch = q != null && w != null ? Math.max(10f, Math.abs(w[0] - q[0])) : 40f;
        final int R = 24;
        float[][] u = remuestrear(xs, ys, n, R);
        if (u == null) return null;
        float lu = u[2][0];
        HashSet<Character> ini = cercanas(cs, xs[0], ys[0], pitch * .8f), fin = cercanas(cs, xs[n - 1], ys[n - 1], pitch * .8f);
        String[] p = pal, nn = nor;
        String[] top = new String[3]; double[] ts = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        for (int i = 0; i < p.length; i++) {
            String c = nn[i];
            if (c.length() < 2 || c.length() > 18 || BLOQUEO.contains(p[i])) continue;
            if (!ini.contains(c.charAt(0)) || !fin.contains(c.charAt(c.length() - 1))) continue;
            String L = letrasTecla(p[i]);
            float[] ix = new float[L.length()], iy = new float[L.length()];
            int m = 0; boolean ok = true; char ant = 0;
            for (int k = 0; k < L.length(); k++) {
                char ch = L.charAt(k);
                if (ch == ant) continue;
                float[] cc = cs.get(ch);
                if (cc == null) { ok = false; break; }
                ix[m] = cc[0]; iy[m] = cc[1]; m++; ant = ch;
            }
            if (!ok || m < 2) continue;
            float[][] v = remuestrear(ix, iy, m, R);
            if (v == null) continue;
            double suma = 0;
            for (int k = 0; k < R; k++) suma += Math.hypot(u[0][k] - v[0][k], u[1][k] - v[1][k]);
            double d = suma / R / pitch + Math.abs(lu - v[2][0]) / pitch * .03;
            if (d > 1.15) continue;
            Integer r = rank.get(p[i]);
            double cost = d * 10 + Math.log((r == null ? 40000 : r) + 10) * .9 - Math.min(puntaje(p[i], prev, prev2), 900) / 120.0;
            for (int k = 0; k < 3; k++) {
                if (cost < ts[k]) {
                    for (int j = 2; j > k; j--) { top[j] = top[j - 1]; ts[j] = ts[j - 1]; }
                    top[k] = p[i]; ts[k] = cost; break;
                }
            }
        }
        if (top[0] == null) return null;
        return top;
    }

    private static double costoCambio(char a, char b) {
        if (a == b) return 0;
        if (a < 256 && b < 256 && !Float.isNaN(POSX[a]) && !Float.isNaN(POSX[b])) {
            double dx = POSX[a] - POSX[b], dy = POSY[a] - POSY[b];
            if (dx * dx + dy * dy <= 2.3) return 0.55; // tecla vecina
        }
        return 1;
    }

    /** Distancia de edición con trasposición y teclas vecinas más baratas. Corta en cuanto supera el máximo. */
    private static final ThreadLocal<double[][]> BUF = new ThreadLocal<double[][]>() {
        @Override protected double[][] initialValue() { return new double[34][34]; }
    };

    static double distancia(String a, String b, double max) {
        int n = a.length(), m = b.length();
        if (n > 32 || m > 32) return max + 1;
        double[][] d = BUF.get();
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) {
            double minFila = Double.MAX_VALUE;
            for (int j = 1; j <= m; j++) {
                char ca = a.charAt(i - 1), cb = b.charAt(j - 1);
                double v = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + costoCambio(ca, cb));
                // letra repetida de más o de menos ("holaa", "coreo") cuesta poco
                if (i > 1 && ca == a.charAt(i - 2)) v = Math.min(v, d[i - 1][j] + 0.6);
                if (j > 1 && cb == b.charAt(j - 2)) v = Math.min(v, d[i][j - 1] + 0.6);
                if (i > 1 && j > 1 && ca == b.charAt(j - 2) && a.charAt(i - 2) == cb) v = Math.min(v, d[i - 2][j - 2] + 0.7);
                d[i][j] = v;
                if (v < minFila) minFila = v;
            }
            if (minFila > max) return max + 1;
        }
        return d[n][m];
    }
}
