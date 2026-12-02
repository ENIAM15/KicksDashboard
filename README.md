# KicksDashboard (ConsenAuto)

Dashboard personalizado en **modo oscuro** para **Android Auto** y pantalla móvil optimizado para **Nissan Kicks e-POWER**.

![Vista previa del Dashboard](preview_dashboard.png)

## Características Principales

- **Reproductor Spotify Neón con Espectro Rítmico (`AudioBeatTracker` + `SpotifyMediaListener`)**:
  - Tarjeta principal izquierda en estilo oscuro con borde degradado naranja/fucsia/morado, carátula, canción, artista, álbum y botón interactivo de favorito.
  - Visualizador de audio en tiempo real (`Visualizer` FFT sobre la mezcla del sistema) con 28 barras espectrales y onda luminosa que pulsan al ritmo de la música.
  - Barra de progreso dinámica en tiempo real y controles completos de reproducción.
- **Mapa GPS en Tiempo Real (`MapTileManager` + `LocationPlaceResolver`)**:
  - Tarjeta horizontal inferior con mosaicos cartográficos reales en modo oscuro (ArcGIS `World_Dark_Gray_Base`), flecha de rumbo y trazo azul del recorrido reciente.
  - Geocodificación inversa en vivo con el nombre de la calle/zona actual, botón para centrar ubicación y acceso directo **Abrir mapa**.
- **Clima en Tiempo Real (`WeatherService`)**:
  - Datos en vivo de Open-Meteo basados en tu ubicación GPS: temperatura actual, descripción en español, ícono vectorial y temperaturas máxima / mínima del día.
- **Velocímetro Transparente (`GpsSpeedTracker`)**:
  - Velocidad en `km/h` e indicador de estado `GPS` flotando limpiamente junto al vehículo.
- **Saludo Dinámico por Horario en Modo Oscuro Permanente (`DashboardState`)**:
  - Mañana (`< 12:00`): *"Buenos días, Nancy"*
  - Tarde (`12:00 - 18:59`): *"Buenas tardes, Nancy"*
  - Noche (`>= 19:00`): *"Buenas noches, Nancy"*

## Instalación Rápida

- **APK compilado listo para instalar**: `ConsenAuto.apk` (también disponible en `release/ConsenAuto.apk`).
- **Por ADB (con origen Play Store para compatibilidad con Android Auto)**: ejecuta `instalar_consen_auto.bat` o:
  ```bash
  adb install -r -i "com.android.vending" ConsenAuto.apk
  ```
- **Por KingInstaller**: copia `ConsenAuto.apk` al teléfono e instálalo desde KingInstaller.
