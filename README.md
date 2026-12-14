# SolarApp Showcase

Eine **rein lokale Offline-Demo-App** für Android, die eine moderne Solar-Monitoring-Oberfläche mit Jetpack Compose, Material 3 und Custom Canvas Charts präsentiert.

## 🎯 Zweck

Diese App ist ein **Showcase-Projekt** für GitHub – sie zeigt UI/UX-Best-Practices, Chart-Rendering und Widget-Integration für eine fiktive 800-Wp-Solaranlage in London. **Keine echte Hardware oder externe APIs sind erforderlich.**

## ✨ Features

- **Jetpack Compose UI** mit Material 3 Design
- **Custom Canvas Charts** für Tagesverlauf, Monats- und Jahreshistorie
- **Glance App Widget** mit Offline-Refresh über WorkManager
- **Offline-Demo-Modus**: Alle Daten werden lokal generiert
- **Dark/Light Theme** mit automatischer Farbpaletten-Anpassung
- **Lokale Sonnenauf-/Sonnenuntergangsberechnung** (NOAA-Algorithmus)
- **Touch-Scrubbing** in Charts mit haptischem Feedback
- **Vollbild-Landschafts-Modus** für detaillierte Chart-Ansicht

## 🛠 Tech-Stack

- **Kotlin** (JDK 21)
- **Jetpack Compose** + Material 3 Expressive
- **Glance** für App Widgets
- **Coroutines** + Flow
- **WorkManager** für Widget-Updates
- **Custom Canvas Drawing** für performante Charts
- **JUnit** für Unit-Tests

## 📦 Build-Anforderungen

- **JDK 21**
- **Android Gradle Plugin 9.2+**
- **minSdk 33** (Android 13+)
- **targetSdk 36** (Android 15)

## 🚀 Installation

```bash
./gradlew testDebugUnitTest assembleDebug --max-workers=2
```

Die App benötigt **keine `local.properties`** oder Netzwerk-Tokens – der Demo-Modus läuft vollständig offline.

## 📊 Demo-Daten

Alle Daten stammen aus `DemoSolarRepository.kt`:

- **Nennleistung:** 800 Wp
- **Tagesziel:** 2000 Wh (Referenzlinie im Chart)
- **Standort:** London (51.5074° N, 0.1278° W, Zeitzone `Europe/London`)
- **Tagesverlauf:** Realistische Sinus-Kurve mit 5-Minuten-Auflösung
- **Prognose:** 1-Stunden-Auflösung ohne Anbieter-Namen
- **Monats-/Jahreshistorie:** Frei erfundene Beispielwerte
- **Netz-Daten:** Statische Demo-Werte (230.2 V, 50.00 Hz)
- **Status-Codes:** Generische Demo-Stati (z. B. `S01 – Normalbetrieb`, `I02 – Leistungsbegrenzung`)

## 🧪 Unit-Tests

```bash
./gradlew testDebugUnitTest
```

Getestet werden:

- `SolarCalculator` (London-Koordinaten, `Europe/London`)
- `ChartAxisScaler`
- `DemoSolarRepository`
- `MetricPopupCalculator`

## 📁 Projekt-Struktur

```
io.github.solarappshowcase.app/
├── data/local/           # DemoSolarRepository, Cache
├── domain/model/         # SolarDashboardData, StatusCatalog
├── domain/usecase/       # SolarCalculator, SavingsCalculator
├── presentation/         # SolarViewModel, SolarUiState
├── ui/components/        # Charts, MetricCards, Hero
├── ui/screens/           # DashboardScreen, Settings
├── ui/theme/             # Material 3 Farbpaletten
├── util/                 # TimeUtils (London), FormatUtils
└── widget/               # SolarWidget, WorkManager-Refresh
```

## 🌍 Internationalisierung

- **Standard-Sprache:** Deutsch
- **Zeitzone:** `Europe/London`
- **Locale-Filter:** `de`, `en`

## 📄 Lizenz

Dieses Projekt ist Open Source und dient als öffentliches Showcase für UI/UX-Techniken in Jetpack Compose.

---

**Hinweis:** Diese App enthält keine echten Daten und stellt keine Verbindung zu realen Solar-Anlagen, Servern oder APIs her.
