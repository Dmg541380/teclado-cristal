# Aura Keyboard

Teclado Android en Java, sin librerías externas y sin internet. Tiene teclas de cristal que se iluminan, texto predictivo en español latino y se puede personalizar casi todo, al estilo de Keys Cafe.

## Compilar en Code on the Go
1. Descomprime el zip y abre la carpeta `TecladoCristal` (la que tiene `settings.gradle`).
2. Espera el Gradle sync. La primera vez necesita internet.
3. Ve a Build → APK de depuración (`assembleDebug`) e instálalo.
4. Abre **Aura Keyboard**, toca Activar y luego Elegir teclado.

Requisitos: Android 10+ (minSdk 29), compileSdk 34, AGP 8.2.2 y Gradle 8.2.
El paquete sigue siendo `com.cristal.teclado`, así que se instala encima de Teclado Cristal.

## Dentro del teclado
- **Barra inteligente**: el botón de cuatro puntos abre una barra que se desliza con estas herramientas: Emojis, Portapapeles, Frases, Corregir, Traducir, Deshacer, Rehacer, Seleccionar todo, Copiar, Cortar, Pegar, Temas y Ajustes. En Ajustes → Barra eliges cuáles se ven y en qué orden.
- **Portapapeles**: guarda un historial de lo que copias. Puedes fijar elementos, borrarlos, buscarlos y ver su categoría (enlace, correo, número o texto). Lo marcado como sensible y lo copiado en campos de contraseña no se guarda.
- **Accesos rápidos**: una fila opcional con tus propias teclas. Cada una escribe un texto (@, .com, tu correo, tu dirección…) o hace una acción (pegar, copiar, cortar, deshacer, rehacer, seleccionar todo).
- **Gestos**:
  - Deslizar sobre la barra espaciadora mueve el cursor.
  - Deslizar a la izquierda desde ⌫ borra palabras.
  - Deslizar sobre las sugerencias deshace (←) o rehace (→).
  - Mantener 123 abre los emojis.
  - Mantener una tecla escribe tildes, ñ, ¿ y ¡.
  - Mantener la barra espaciadora cambia de teclado.
- **Corregir** revisa todo el texto antes del cursor.
- **Traducir** abre Google Traductor sobre la app (necesita tenerlo instalado).

## Ajustes (6 secciones)
Cada sección muestra lo básico; lo demás está en el botón **Avanzado** al final.
- **Inicio**: logo, 30 estilos listos (un toque cambia todo: colores, forma y efectos) y las 6 secciones.
- **Apariencia**: presets, colores, diseño y cristal, con vista previa en vivo.
- **Efectos**: 14 efectos combinables (Torcer 3D, Luz, Onda, Destello, Neón, Pulso, Gotas, Chispas, Estrellas, Corazones, Confeti, Halo, Hundir, Rebote), 6 combos listos y color arcoíris, fijo o aleatorio.
- **Teclas y barra**: accesos rápidos, fila de números, frases y herramientas de la barra.
- **Sonido y vibración**.
- **Escritura y gestos**: idioma, corrección, diccionario personal, cursor y borrar palabras.
- **Más**: portapapeles, memoria (RAM) y restablecer.

## Colombia
Subtipo Español (Colombia), vocabulario colombiano (parce, chimba, bacano, Nequi, Transmilenio, cédula…), símbolo # en la capa 123, `$`, accesos `+57` y `.com.co`. Mantén pulsado un número para escribir su símbolo (3 → #, 4 → $).

## Memoria (RAM)
Ajustes → Memoria (RAM), o la herramienta Memoria de la barra: muestra lo que usa el teclado y permite elegir Normal, Ahorro o Mínimo.

## No incluido (por ahora)
- GIF y stickers: necesitan una API en línea y la app no usa internet.
- Asistente de IA.
- Escritura deslizando (swipe).
- Un color distinto por cada tecla.
- Mover teclas una por una.

## Archivos
- `TecladoService.java`: escritura, barra, paneles de portapapeles y frases, y acciones.
- `TecladoView.java`: dibujo, efectos, barra deslizable, accesos y gestos.
- `Estilo.java`: temas, presets y temas guardados.
- `Datos.java`: herramientas, accesos, frases y portapapeles.
- `Respuesta.java`: sonidos sintetizados y vibración.
- `Predictor.java` y `Diccionario.java`: predicción, corrección y aprendizaje.
- `assets/palabras.txt`: 40.000 palabras tomadas de FrequencyWords (CC BY-SA 4.0).
- `AjustesActivity.java`: centro de ajustes.

## Versión 2.1
- 14 máscaras nuevas en "Estilos listos": iOS Liquid (principal, por defecto), Fighter Toy, Girlie, Kawaii Candy, Visão Noturna, T.E.R.M.I.N.A.L., Tron Legacy, Classic Gim OLED, BLNYLW., Cherry RGB, Neón Arcoíris, Luz Azul, RGB Mecánico, Blanco Naranja.
- Sugerencias de siguiente palabra con trigramas, recencia y vocabulario colombiano.
- Tecla # visible en la fila inferior; la versión instalada aparece bajo el nombre en Ajustes.
- En las máscaras con números, mantener pulsadas q, w, r, t, y, p escribe 1, 2, 4, 5, 6, 0.
- No incluido: fila de emojis con flecha del primer diseño, "A/a" en la fila inferior, popup de alternas, escritura deslizante.

## Versión 2.2
- Predeterminado iOS Liquid: teclas de vidrio, fila de emojis con flecha (se oculta con la flecha y se reactiva en Ajustes > Teclas), "continuar" como texto.
- Dibujo más ligero: degradados en caché, ondas sin degradado por cuadro, sin sombras de texto en reposo.
- Al actualizar se aplica una vez el estilo iOS Liquid.

## Versión 2.3
- Autocorrección conservadora: solo corrige cuando hay una candidata clara usando las dos palabras anteriores; palabras desconocidas, nombres, marcas y palabras con mayúsculas internas se dejan como están.
- Una palabra nueva se considera conocida al escribirla 2 veces; si deshaces una corrección, ya no se vuelve a cambiar.

## Versión 2.4
- Lista de 115 mil palabras válidas del español (assets/validas.txt, sacada de la lista es_wordlist de FUTO Keyboard / LatinIME, uso personal): el corrector ya no cambia palabras que sí existen aunque sean poco comunes. Se carga solo en el modo de memoria Normal.
- Completa palabras aunque el inicio tenga un error de dedo ("hlo" → "hola").
- Corrección con margen algo menos estricto que 2.3.

## Versión 2.5
- Escritura deslizante: desliza el dedo sobre las letras y suelta; se escribe la palabra con espacio. Las alternativas aparecen en la barra de sugerencias (toca una para cambiarla). Se activa o desactiva en Ajustes > Escritura.
- Reconoce la palabra comparando la ruta del dedo con la ruta ideal de cada palabra, más frecuencia y contexto.

## Versión 2.6
- Desenfoque real detrás del teclado activado por defecto (Android 12+, requiere efectos de desenfoque activos en el sistema); ya no depende de la altura de la ventana.
- Vista previa ampliada de la letra al pulsar.
- Mantener pulsada una letra abre un menú de tildes y número: se desliza y se suelta sobre la opción (á à ä â, é…, ñ, ç, 1–0 en la fila superior).
- Animación de resorte al pulsar y soltar; brillo de vidrio en las teclas del estilo iOS Liquid.

## Versión 2.7 (auditoría)
- Copia de seguridad desactivada (allowBackup=false): lo aprendido y el historial del portapapeles ya no suben a la copia de Google.
- Escritura deslizante desactivada en campos de contraseña, correo y direcciones.
- Corrector: reutiliza memoria en cada cálculo (antes creaba miles de arreglos por tecla al sugerir con errores).
- Lo aprendido se guarda 2 s después de la última palabra y al cerrar el teclado (antes se escribía a disco en cada espacio).

## Versión 2.8 (fluidez)
- Las sugerencias se calculan en un hilo aparte: escribir ya no espera al cálculo de palabras.
- Índice del diccionario por primeras letras: el cálculo recorre cientos de palabras en vez de 40 mil.
- Se ignora el aviso duplicado de cursor que llegaba tras cada letra (antes se calculaba dos veces por tecla).
- Sonidos creados y reproducidos fuera del hilo principal (la primera pulsación con sonido ya no se atasca).
- Tipografías en caché al dibujar sugerencias.

## Versión 2.9 (sin lag)
- El corrector y las sugerencias ya no se esperan entre sí: la barra espaciadora no se queda quieta después de nombres o jerga, y si las sugerencias ya calcularon la corrección, el espacio la reutiliza.
- Al escribir rápido se saltan las sugerencias de letras que ya pasaron.
- Ya no se pone más lento con el uso: las palabras aprendidas se preparan una sola vez y no en cada letra.
- La escritura deslizante se reconoce en un hilo aparte (el teclado no se traba al soltar el dedo).
- Al tocar una sugerencia se escribe exactamente la palabra que se ve.
- Lo aprendido se lee del disco solo si cambió en Ajustes, y se guarda en un hilo aparte.
- La animación 3D al aparecer viene apagada de fábrica (se enciende en Ajustes → Apariencia).
- El punto y la coma van pegados en correos, webs, campos de números y después de un número: gmail.com, 1.500, 3,5.
- Dibujo más ligero: las máscaras se crean una sola vez.
- "Restablecer todo" ya conserva también las frases aprendidas de tres palabras.

## Versión 3.0 (ajustes cortos)
- Ajustes más cortos: cada sección muestra solo lo básico y lo demás queda en **Avanzado**.
  - Apariencia: estilos, opacidad y altura. Efectos: combos e intensidad. Teclas: las tres filas. Sonido: sonido, volumen, vibración e intensidad. Escritura: predicción, corrección, deslizar y mayúsculas. Más: portapapeles.
- Portapapeles: lo copiado sin fijar se borra solo después de 1 hora (códigos, direcciones…). Lo fijado se queda. Se puede apagar en Más.
- Corrector: en los modos Ahorro y Mínimo ya no cambia palabras raras bien escritas. La lista de 115.000 palabras válidas ahora se guarda compacta (unos 2 MB en vez de más de 10 MB), así que se carga en los tres modos.
- Se quitó el aviso viejo que decía que la escritura deslizante no estaba incluida.
