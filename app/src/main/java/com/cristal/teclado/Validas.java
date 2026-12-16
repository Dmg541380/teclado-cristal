package com.cristal.teclado;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;

/** Palabras válidas del español guardadas compactas: el archivo validas.txt tal cual (bytes) más dónde
 *  empieza cada palabra, y se busca por mitades. Ocupa cerca de 1,7 MB (como HashSet eran más de 10 MB),
 *  así que se carga en todos los modos de memoria y el corrector deja quietas las palabras raras bien
 *  escritas también en Ahorro y Mínimo (v3.0). */
final class Validas {
    static final Validas VACIA = new Validas(new byte[0], new int[0]);

    private final byte[] datos;
    private final int[] inicio;

    private Validas(byte[] datos, int[] inicio) { this.datos = datos; this.inicio = inicio; }

    int tamano() { return inicio.length; }

    /** Lee una palabra por línea (UTF-8). Si el archivo no viene ordenado, lo ordena en memoria. */
    static Validas leer(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream(1 << 20);
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
        final byte[] d = bo.toByteArray();
        int lineas = 1;
        for (byte b : d) if (b == '\n') lineas++;
        int[] ini = new int[lineas];
        int k = 0, s = 0;
        for (int i = 0; i <= d.length; i++) {
            if (i == d.length || d[i] == '\n') {
                if (i > s && !(i - s == 1 && d[s] == '\r')) ini[k++] = s;
                s = i + 1;
            }
        }
        ini = Arrays.copyOf(ini, k);
        final Validas v = new Validas(d, ini);
        boolean ordenado = true;
        for (int i = 1; i < k && ordenado; i++) if (v.compararLineas(ini[i - 1], ini[i]) > 0) ordenado = false;
        if (ordenado) return v;
        Integer[] o = new Integer[k];
        for (int i = 0; i < k; i++) o[i] = ini[i];
        Arrays.sort(o, new Comparator<Integer>() { @Override public int compare(Integer a, Integer b) { return v.compararLineas(a, b); } });
        int[] ord = new int[k];
        for (int i = 0; i < k; i++) ord[i] = o[i];
        return new Validas(d, ord);
    }

    boolean contiene(String w) {
        if (inicio.length == 0 || w == null || w.isEmpty()) return false;
        byte[] clave = w.getBytes(StandardCharsets.UTF_8);
        int lo = 0, hi = inicio.length - 1;
        while (lo <= hi) {
            int m = (lo + hi) >>> 1;
            int c = comparar(clave, inicio[m]);
            if (c == 0) return true;
            if (c < 0) hi = m - 1; else lo = m + 1;
        }
        return false;
    }

    private boolean fin(int p) { return p >= datos.length || datos[p] == '\n' || datos[p] == '\r'; }

    /** Compara la palabra buscada con la línea que empieza en p (por bytes, como "sort" con LC_ALL=C). */
    private int comparar(byte[] clave, int p) {
        for (int i = 0; ; i++) {
            boolean finClave = i == clave.length, finLinea = fin(p + i);
            if (finClave || finLinea) return finClave == finLinea ? 0 : finClave ? -1 : 1;
            int a = clave[i] & 0xff, b = datos[p + i] & 0xff;
            if (a != b) return a - b;
        }
    }

    private int compararLineas(int p, int q) {
        for (int i = 0; ; i++) {
            boolean fp = fin(p + i), fq = fin(q + i);
            if (fp || fq) return fp == fq ? 0 : fp ? -1 : 1;
            int a = datos[p + i] & 0xff, b = datos[q + i] & 0xff;
            if (a != b) return a - b;
        }
    }
}
