<p align="center">
  <img src="docs/banner.png" alt="Teclado Cristal: teclado de cristal para Android con texto predictivo en español" width="100%">
</p>

<p align="center">
  Teclado para Android con teclas de cristal que se iluminan y hacen una onda de luz al tocarlas,<br>
  texto predictivo en español de Colombia y escritura deslizante. Hecho en Java. Lo que escribes nunca sale de tu teléfono.
</p>

<p align="center">
  <a href="https://github.com/Dmg541380/teclado-cristal/raw/main/descargas/TecladoCristal-3.0.apk"><img src="https://img.shields.io/badge/versi%C3%B3n-3.0-3DDC84?logo=android&logoColor=white" alt="Versión 3.0"></a>
  <img src="https://img.shields.io/badge/Android-10%2B-555" alt="Necesita Android 10 o más nuevo">
  <img src="https://img.shields.io/badge/privado-lo%20que%20escribes%20no%20sale-2ea44f" alt="Lo que escribes no sale de tu teléfono">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-MIT-blue" alt="Licencia MIT"></a>
</p>

<p align="center">
  <a href="https://github.com/Dmg541380/teclado-cristal/raw/main/descargas/TecladoCristal-3.0.apk"><img src="https://img.shields.io/badge/Descargar%20APK-3.0-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Descargar el APK de Teclado Cristal 3.0" height="44"></a>
</p>

<p align="center">
  <b>Diego García</b> · gratis y de código abierto ·
  <a href="#donaciones">Donaciones</a> ·
  también hice <a href="https://github.com/Dmg541380/dmg-sound">DMG Sound</a> y <a href="https://github.com/Dmg541380/aura-launcher">Aura Launcher</a>
</p>

<p align="center"><sub><b>English:</b> Teclado Cristal (Aura Keyboard) is a free, open-source Android keyboard with glowing glass keys,
Colombian Spanish word prediction and glide typing. It only goes online from its settings screen to check for new versions, never while you type, and nothing you type ever leaves your phone. The app is in Spanish.</sub></p>

<p align="center">Si te gusta, dale una estrella (<b>Star</b>, arriba a la derecha): así GitHub se lo muestra a más gente.</p>

---

## Qué hace

- **Teclas de cristal** que se iluminan, con 14 efectos combinables (onda, luz, neón, destello, gotas, chispas…) y 30 estilos listos. El estilo de fábrica es el vidrio tipo iOS.
- **Texto predictivo en español de Colombia:** sugerencias de la siguiente palabra, vocabulario colombiano (parce, bacano, Nequi, cédula…), `#` y `$` a mano, accesos `+57` y `.com.co`.
- **Corrector prudente:** solo corrige cuando está seguro y deja quietas las palabras raras bien escritas, los nombres y las marcas.
- **Escritura deslizante:** desliza el dedo sobre las letras y suelta.
- **Barra inteligente:** emojis, portapapeles, frases, corregir, traducir, deshacer, rehacer y más.
- **Portapapeles con historial:** lo que no fijas se borra solo después de 1 hora; lo copiado en contraseñas no se guarda.
- **Gestos:** cursor con la barra espaciadora, borrar palabras deslizando desde ⌫, tildes y ñ manteniendo una tecla.
- **Ajustes cortos:** lo básico a la vista y lo demás en **Avanzado**. Control del consumo de memoria (Normal, Ahorro, Mínimo).
- **Privado:** solo se conecta desde Ajustes para ver si hay una versión nueva, nunca mientras escribes. No envía nada de lo que escribes, y todo lo que aprende se queda en tu teléfono.

La lista completa de cambios, versión por versión, está en [docs/HISTORIAL.md](docs/HISTORIAL.md).

## Capturas

<p align="center">
  <img src="docs/captura-1.jpg" alt="Teclado Cristal abierto en la pantalla de Apariencia, con los estilos listos" width="30%">
  <!-- más capturas: docs/captura-2.jpg, captura-3.jpg… -->
</p>

## Descargar

1. Baja el [APK del Teclado Cristal 3.0](https://github.com/Dmg541380/teclado-cristal/raw/main/descargas/TecladoCristal-3.0.apk) (también está en la carpeta `descargas/`).
2. Ábrelo en el teléfono y permite instalar apps de esta fuente.
3. Abre **Aura Keyboard**, toca **Activar** y luego **Elegir teclado**.

Necesita Android 10 o más nuevo. Si ya tenías Teclado Cristal, se instala encima sin perder lo aprendido.

## Compilar

En el teléfono con **Code on the Go**:

1. Descarga el código (**Code → Download ZIP**) y descomprímelo.
2. En Code on the Go abre la carpeta que tiene `settings.gradle`.
3. Espera a que Gradle sincronice (la primera vez necesita internet) y compila `app` (**assembleDebug** o **assembleRelease**).

En un PC: `./gradlew assembleDebug`.

Requisitos: compileSdk 34, minSdk 29, AGP 8.2.2, Gradle 8.2, Java 8. Sin librerías externas.

## Estructura

```
app/src/main/java/com/cristal/teclado/
  TecladoService.java     escritura, barra, portapapeles y frases
  TecladoView.java        dibujo, efectos y gestos
  Predictor.java          predicción, corrección y aprendizaje
  AjustesActivity.java    ajustes
  Estilo.java             temas y estilos listos
app/src/main/assets/
  palabras.txt            40.000 palabras más usadas
  validas.txt             115.000 palabras válidas (para no corregir de más)
  licencias/              licencias de las listas de palabras
```

## Créditos

- `palabras.txt`: [FrequencyWords](https://github.com/hermitdave/FrequencyWords), de Hermit Dave. CC BY-SA 4.0.
- `validas.txt`: derivada del diccionario es_wordlist del teclado LatinIME de Android (AOSP, Apache 2.0), tal como lo distribuye [FUTO Keyboard](https://github.com/futo-org/android-keyboard). Detalles en [assets/licencias](app/src/main/assets/licencias/LISTAS-DE-PALABRAS.md).

## Donaciones

El teclado es gratis. Si te sirve y quieres apoyar el proyecto, puedes dejar una propina.

Dona con **Nequi** o con cualquier banco por **Bre-B** escaneando este código:

<img src="docs/nequi-qr.jpg" alt="Código QR de Nequi / Bre-B de Diego García" width="220">

Gracias de corazón: cada aporte ayuda a seguir mejorando la app.

## Licencia

El código está bajo la [licencia MIT](LICENSE). Las listas de palabras conservan sus propias licencias (ver Créditos).
