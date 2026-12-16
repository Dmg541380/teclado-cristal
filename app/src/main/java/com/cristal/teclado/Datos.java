package com.cristal.teclado;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Datos del usuario: herramientas de la barra, accesos rápidos, frases y portapapeles. */
final class Datos {
    private Datos() {}

    // ================= herramientas de la barra =================
    static final String[][] HERRAMIENTAS = {
        {"emoji", "Emojis"}, {"clip", "Portapapeles"}, {"frases", "Frases"}, {"corregir", "Corregir"},
        {"traducir", "Traducir"}, {"deshacer", "Deshacer"}, {"rehacer", "Rehacer"}, {"todo", "Seleccionar todo"},
        {"copiar", "Copiar"}, {"cortar", "Cortar"}, {"pegar", "Pegar"}, {"temas", "Temas"}, {"memoria", "Memoria"}, {"ajustes", "Ajustes"}};

    static String nombreHerramienta(String id) {
        for (String[] h : HERRAMIENTAS) if (h[0].equals(id)) return h[1];
        return id;
    }

    /** Orden completo (visibles y ocultas). */
    static List<String> ordenHerramientas(SharedPreferences p) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("barraOrden", "[]"));
            for (int i = 0; i < a.length(); i++) if (existe(a.getString(i)) && !out.contains(a.getString(i))) out.add(a.getString(i));
        } catch (Exception ignored) {}
        for (String[] h : HERRAMIENTAS) if (!out.contains(h[0])) out.add(h[0]);
        return out;
    }

    private static boolean existe(String id) { for (String[] h : HERRAMIENTAS) if (h[0].equals(id)) return true; return false; }

    static boolean herramientaVisible(SharedPreferences p, String id) {
        return !p.getString("barraOcultas", "").contains("|" + id + "|");
    }

    static List<String> herramientasVisibles(SharedPreferences p) {
        List<String> out = new ArrayList<>();
        for (String id : ordenHerramientas(p)) if (herramientaVisible(p, id)) out.add(id);
        return out;
    }

    static void guardarOrden(SharedPreferences p, List<String> orden) {
        p.edit().putString("barraOrden", new JSONArray(orden).toString()).apply();
    }

    static void setVisible(SharedPreferences p, String id, boolean v) {
        String s = p.getString("barraOcultas", "").replace("|" + id + "|", "");
        if (!v) s += "|" + id + "|";
        p.edit().putString("barraOcultas", s).apply();
    }

    // ================= accesos rápidos (fila de teclas propias) =================
    /** Cada acceso: etiqueta + texto a escribir, o etiqueta + acción (pegar, copiar, deshacer, rehacer, todo, cortar). */
    static final String[][] ACCIONES = {{"pegar", "Pegar"}, {"copiar", "Copiar"}, {"cortar", "Cortar"},
        {"deshacer", "Deshacer"}, {"rehacer", "Rehacer"}, {"todo", "Seleccionar todo"}};

    static List<String[]> accesos(SharedPreferences p) {
        List<String[]> out = new ArrayList<>();
        String def = "[[\"@\",\"@\",\"\"],[\"#\",\"#\",\"\"],[\".com\",\".com\",\"\"],[\".co\",\".com.co\",\"\"],[\"+57\",\"+57 \",\"\"],[\"Pegar\",\"\",\"pegar\"]]";
        try {
            JSONArray a = new JSONArray(p.getString("accesos", def));
            for (int i = 0; i < a.length(); i++) {
                JSONArray e = a.getJSONArray(i);
                out.add(new String[]{e.getString(0), e.optString(1, ""), e.optString(2, "")});
            }
        } catch (Exception ignored) {}
        return out;
    }

    static void guardarAccesos(SharedPreferences p, List<String[]> l) {
        JSONArray a = new JSONArray();
        for (String[] e : l) { JSONArray x = new JSONArray(); x.put(e[0]); x.put(e[1]); x.put(e[2]); a.put(x); }
        p.edit().putString("accesos", a.toString()).apply();
    }

    // ================= frases frecuentes =================
    static List<String> frases(SharedPreferences p) {
        List<String> out = new ArrayList<>();
        String def = "[\"Ya voy en camino\",\"Te llamo en un momento\",\"Gracias, que estés bien\",\"¿Dónde estás?\"]";
        try { JSONArray a = new JSONArray(p.getString("frases", def)); for (int i = 0; i < a.length(); i++) out.add(a.getString(i)); }
        catch (Exception ignored) {}
        return out;
    }

    static void guardarFrases(SharedPreferences p, List<String> l) {
        p.edit().putString("frases", new JSONArray(l).toString()).apply();
    }

    // ================= portapapeles =================
    static final class Clip { String texto; boolean fijado; long t; }
    /** Tiempo que dura lo copiado sin fijar: 1 hora. */
    static final long VENCE_CLIP = 60L * 60 * 1000;

    static List<Clip> portapapeles(SharedPreferences p) {
        List<Clip> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("clips", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Clip c = new Clip(); c.texto = o.getString("x"); c.fijado = o.optBoolean("f"); c.t = o.optLong("t");
                out.add(c);
            }
        } catch (Exception ignored) {}
        // lo no fijado se borra solo después de 1 hora (códigos, direcciones, etc.)
        if (p.getBoolean("clipVence", true)) {
            long limite = System.currentTimeMillis() - VENCE_CLIP;
            int antes = out.size();
            java.util.Iterator<Clip> it = out.iterator();
            while (it.hasNext()) { Clip c = it.next(); if (!c.fijado && c.t < limite) it.remove(); }
            if (out.size() != antes) guardarClips(p, out);
        }
        // fijados primero, luego del más nuevo al más viejo
        java.util.Collections.sort(out, (a, b) -> a.fijado != b.fijado ? (a.fijado ? -1 : 1) : Long.compare(b.t, a.t));
        return out;
    }

    static void guardarClips(SharedPreferences p, List<Clip> l) {
        JSONArray a = new JSONArray();
        try { for (Clip c : l) a.put(new JSONObject().put("x", c.texto).put("f", c.fijado).put("t", c.t)); } catch (Exception ignored) {}
        p.edit().putString("clips", a.toString()).apply();
    }

    static void agregarClip(SharedPreferences p, String texto) {
        if (texto == null) return;
        texto = texto.trim();
        if (texto.isEmpty() || texto.length() > 3000) return;
        int max = p.getInt("clipMax", 30);
        List<Clip> l = portapapeles(p);
        Clip existente = null;
        for (Clip c : l) if (c.texto.equals(texto)) existente = c;
        if (existente != null) { existente.t = System.currentTimeMillis(); }
        else { Clip c = new Clip(); c.texto = texto; c.t = System.currentTimeMillis(); l.add(c); }
        // recortar los no fijados más viejos
        java.util.Collections.sort(l, (a, b) -> a.fijado != b.fijado ? (a.fijado ? -1 : 1) : Long.compare(b.t, a.t));
        int sueltos = 0;
        List<Clip> fin = new ArrayList<>();
        for (Clip c : l) { if (c.fijado) fin.add(c); else if (sueltos++ < max) fin.add(c); }
        guardarClips(p, fin);
    }

    /** Etiqueta simple para el portapapeles: Enlace, Correo, Número o Texto. */
    static String categoria(String s) {
        String t = s.trim();
        if (t.matches("(?i)^(https?://|www\\.)\\S+$")) return "Enlace";
        if (t.matches("^[\\w.+-]+@[\\w-]+\\.[\\w.]+$")) return "Correo";
        if (t.matches("^[+\\d][\\d\\s()-]{5,}$")) return "Número";
        return "Texto";
    }
}
