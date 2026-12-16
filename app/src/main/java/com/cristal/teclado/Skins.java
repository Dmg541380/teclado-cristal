package com.cristal.teclado;

import android.graphics.Color;

/** Máscaras (skins) del teclado: cada una define cómo se dibuja cada tecla, no solo los colores. */
final class Skins {
    private Skins() {}

    // estilo de tecla
    static final int KEYCAP = 1;    // tecla con relieve (cara + borde inferior)
    static final int CRISTAL = 2;   // vidrio esmerilado translúcido
    static final int CONTORNO = 3;  // fondo oscuro con borde fino y brillo

    static final int IOS = 1, FIGHTER = 2, GIRLIE = 3, KAWAII = 4, NOCTURNA = 5, TERMINAL = 6, TRON = 7, GIM = 8,
        BLNYLW = 9, CHERRY = 10, NEON = 11, LUZ_AZUL = 12, RGB = 13, BLANCO = 14;

    static final class Def {
        final String nombre; final int estilo; final int radio; final int panelA, panelB;
        final boolean pastillas, ovalo, brillaTexto, brillaBorde;
        Def(String n, int e, int r, int a, int b, boolean p, boolean o, boolean bt, boolean bb) {
            nombre = n; estilo = e; radio = r; panelA = a; panelB = b; pastillas = p; ovalo = o; brillaTexto = bt; brillaBorde = bb;
        }
    }

    private static int rgb(int r, int g, int b) { return Color.rgb(r, g, b); }

    /** Las máscaras no cambian: se crean una vez y se reutilizan (antes se creaba una por tecla en cada cuadro). */
    private static final Def[] CACHE = new Def[32];
    static Def def(int id) {
        if (id <= 0 || id >= CACHE.length) return crear(id);
        Def d = CACHE[id];
        if (d == null) { d = crear(id); CACHE[id] = d; }
        return d;
    }

    private static Def crear(int id) {
        switch (id) {
            case IOS: return new Def("iOS Liquid", CRISTAL, 62, Color.argb(150, 40, 30, 28), Color.argb(168, 30, 22, 20), true, false, false, false);
            case FIGHTER: return new Def("Fighter Toy", KEYCAP, 50, rgb(24, 78, 160), rgb(20, 66, 142), false, false, false, false);
            case GIRLIE: return new Def("Girlie", KEYCAP, 50, rgb(241, 239, 240), rgb(232, 230, 233), false, false, false, false);
            case KAWAII: return new Def("Kawaii Candy", KEYCAP, 56, rgb(244, 192, 228), rgb(238, 182, 222), false, true, false, false);
            case NOCTURNA: return new Def("Visão Noturna", KEYCAP, 56, rgb(8, 42, 29), rgb(6, 33, 22), false, true, false, false);
            case TERMINAL: return new Def("T.E.R.M.I.N.A.L.", CONTORNO, 40, Color.BLACK, Color.BLACK, false, false, true, false);
            case TRON: return new Def("Tron Legacy", CONTORNO, 40, rgb(14, 11, 5), rgb(10, 8, 3), false, false, true, false);
            case GIM: return new Def("Classic Gim OLED", CONTORNO, 45, Color.BLACK, Color.BLACK, false, false, true, false);
            case BLNYLW: return new Def("BLNYLW.", KEYCAP, 50, rgb(76, 82, 95), rgb(70, 76, 89), false, false, false, false);
            case CHERRY: return new Def("Cherry RGB", KEYCAP, 40, rgb(30, 30, 33), rgb(24, 24, 27), false, false, false, true);
            case NEON: return new Def("Neón Arcoíris", CONTORNO, 45, Color.BLACK, Color.BLACK, false, false, true, true);
            case LUZ_AZUL: return new Def("Luz Azul", KEYCAP, 40, rgb(4, 17, 30), rgb(3, 12, 22), false, false, true, true);
            case RGB: return new Def("RGB Mecánico", CONTORNO, 35, Color.BLACK, Color.BLACK, false, false, true, false);
            case BLANCO: return new Def("Blanco Naranja", KEYCAP, 30, rgb(206, 206, 210), rgb(200, 200, 204), false, false, false, false);
        }
        return null;
    }

    /** Color según la posición horizontal (0..1): arcoíris suave. */
    static int arco(float x, float s, float v) {
        return Color.HSVToColor(new float[]{Math.max(0f, Math.min(1f, x)) * 300f, s, v});
    }

    private static int hash(String c, int n) { return Math.abs(c.hashCode()) % n; }
    private static boolean esLetra(String c) { return c.length() == 1 && Character.isLetter(c.charAt(0)); }
    private static boolean esFilaLetras(String c) { return esLetra(c); }

    // ---------- relleno de la cara (0 = sin relleno) ----------
    static int relleno(int id, String c, int fila, float x) {
        boolean letra = esLetra(c);
        switch (id) {
            case IOS:
                if (letra) return Color.argb(88, 238, 222, 214);
                return c.equals("space") ? Color.argb(104, 238, 222, 214) : 0;
            case FIGHTER: {
                final int AZUL = rgb(30, 100, 215), ROJO = rgb(205, 30, 35), AMAR = rgb(250, 190, 15), VERDE = rgb(56, 150, 72);
                switch (c) {
                    case "q": return ROJO; case "w": return AMAR; case "e": return VERDE; case "p": return AZUL;
                    case "a": case "l": return AZUL;
                    case "space": return AMAR; case "enter": return ROJO;
                }
                return letra ? rgb(241, 241, 238) : AZUL;
            }
            case GIRLIE:
                if (letra) return fila <= 0 ? rgb(236, 236, 238) : fila == 1 ? rgb(250, 218, 228) : rgb(245, 175, 198);
                switch (c) {
                    case "shift": case "del": return rgb(228, 110, 150); case "123": return rgb(205, 130, 155);
                    case "coma": case "punto": case "#": return rgb(225, 60, 110); case "emoji": return rgb(235, 105, 150);
                    default: return rgb(130, 20, 60);
                }
            case KAWAII: {
                final int[] P = {rgb(247, 205, 228), rgb(188, 165, 238), rgb(176, 208, 238), rgb(238, 105, 180), rgb(246, 242, 250), rgb(210, 190, 244)};
                if (letra) return P[hash(c, P.length)];
                switch (c) {
                    case "shift": case "del": return rgb(165, 135, 228); case "123": return rgb(205, 160, 228);
                    case "coma": case "#": return rgb(176, 208, 238); case "emoji": case "enter": return rgb(232, 70, 165);
                    case "space": return rgb(244, 200, 226); default: return rgb(246, 242, 250);
                }
            }
            case NOCTURNA: {
                final int[] G = {rgb(36, 120, 88), rgb(46, 140, 102), rgb(70, 165, 125), rgb(110, 195, 160), rgb(170, 225, 200)};
                if (letra) return G[hash(c, G.length)];
                return c.equals("space") ? rgb(52, 150, 108) : rgb(22, 66, 48);
            }
            case TERMINAL: return c.equals("enter") ? rgb(30, 255, 70) : 0;
            case TRON:
                if (c.equals("shift") || c.equals("enter")) return rgb(246, 178, 52);
                return rgb(22, 18, 8);
            case GIM:
                switch (c) {
                    case "shift": return rgb(240, 200, 20); case "123": return rgb(30, 100, 215);
                    case "del": return rgb(215, 40, 40); case "enter": return rgb(30, 150, 60);
                }
                return rgb(34, 34, 38);
            case BLNYLW:
                if (c.equals("p") || c.equals("l") || c.equals("del") || c.equals("space")) return rgb(255, 200, 70);
                if (letra && !c.equals("q") && !c.equals("o")) return rgb(242, 242, 242);
                return rgb(82, 108, 132);
            case CHERRY: return letra ? rgb(62, 62, 66) : rgb(52, 52, 56);
            case NEON: return rgb(14, 14, 16);
            case LUZ_AZUL: return rgb(10, 34, 52);
            case RGB: return rgb(10, 10, 12);
            case BLANCO:
                if (c.equals("shift") || c.equals("enter") || c.equals("del")) return rgb(232, 88, 32);
                return letra ? rgb(236, 236, 234) : rgb(224, 224, 222);
        }
        return 0;
    }

    // ---------- color de la letra o ícono ----------
    static int texto(int id, String c, int fila, float x) {
        boolean letra = esLetra(c);
        switch (id) {
            case IOS: return Color.WHITE;
            case FIGHTER:
                if (c.equals("f") || c.equals("j")) return rgb(205, 30, 35);
                if (c.equals("w")) return rgb(40, 40, 44);
                return letra && !c.equals("q") && !c.equals("e") && !c.equals("p") && !c.equals("a") && !c.equals("l") ? rgb(45, 45, 50) : Color.WHITE;
            case GIRLIE:
                if (letra) return rgb(120, 18, 55);
                return c.equals("space") || c.equals("enter") ? Color.WHITE : Color.WHITE;
            case KAWAII:
                if (c.equals("emoji") || c.equals("enter")) return Color.WHITE;
                return rgb(92, 62, 112);
            case NOCTURNA: {
                int f = relleno(id, c, fila, x);
                return Color.green(f) > 150 ? rgb(14, 70, 48) : rgb(205, 242, 222);
            }
            case TERMINAL:
                if (c.equals("enter")) return Color.BLACK;
                return letra ? rgb(78, 92, 78) : rgb(20, 210, 60);
            case TRON:
                if (c.equals("shift") || c.equals("enter")) return rgb(40, 26, 4);
                return rgb(255, 170, 30);
            case GIM:
                if (c.equals("shift")) return rgb(40, 30, 0);
                if (c.equals("123") || c.equals("del") || c.equals("enter")) return Color.WHITE;
                return arco(x, .85f, 1f);
            case BLNYLW:
                if (c.equals("p") || c.equals("l") || c.equals("del") || c.equals("space")) return rgb(50, 44, 30);
                return letra && !c.equals("q") && !c.equals("o") ? rgb(40, 44, 52) : Color.WHITE;
            case CHERRY: return Color.WHITE;
            case NEON: return arco(x, .55f, 1f);
            case LUZ_AZUL: return rgb(110, 238, 255);
            case RGB: return arco(x, .9f, 1f);
            case BLANCO: return c.equals("shift") || c.equals("enter") || c.equals("del") ? Color.WHITE : rgb(70, 70, 72);
        }
        return 0;
    }

    // ---------- borde o brillo del contorno (0 = ninguno) ----------
    static int borde(int id, String c, int fila, float x) {
        switch (id) {
            case TERMINAL: return c.equals("enter") ? 0 : esLetra(c) ? 0 : rgb(0, 150, 45);
            case TRON: return rgb(62, 46, 14);
            case GIM: return rgb(54, 54, 60);
            case CHERRY: return arco(x, .9f, 1f);
            case NEON: return arco(x, .8f, 1f);
            case LUZ_AZUL: return rgb(30, 150, 215);
        }
        return 0;
    }
}
