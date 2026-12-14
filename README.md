# SolarApp Showcase

[![Android CI](https://github.com/eule1403/solarapp-showcase/actions/workflows/ci.yml/badge.svg)](https://github.com/eule1403/solarapp-showcase/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

Eine lokale Offline-Demo-App für Android, die eine moderne Solar-Monitoring-Oberfläche mit **Jetpack Compose**, **Material 3** und **Custom Canvas Charts** präsentiert.

## 🎯 Zweck

Dieses Showcase-Projekt demonstriert UI/UX-Konzepte, performantes Canvas-Rendering und Homescreen-Widgets anhand einer simulierten **800-Wp-Solaranlage** in London. Die App läuft vollständig autark ohne externe APIs oder zusätzliche Konfiguration.

## ✨ Features

- **Jetpack Compose UI** im Material-3-Design mit dynamischer Hell-/Dunkel-Farbpalette
- **Custom Canvas Charts** für Tagesverlauf, Monats- und Jahreshistorie inklusive Touch-Scrubbing und haptischem Feedback
- **Vollbild-Landschaftsmodus** für detaillierte Verlaufs- und Prognoseanalysen
- **Glance App Widget** mit Offline-Aktualisierung über `WorkManager`
- **Astronomische Tageslicht-Berechnung** (NOAA-Algorithmus für Sonnenauf- und Sonnenuntergang)
- **Lokaler Demo-Datengenerator** mit realistischen Tages-, Monats- und Jahreskurven

## 🏗 Architektur & Testbarkeit

- **MVVM & Unidirectional Data Flow:** `SolarViewModel` stellt den gesamten UI-Zustand über reaktive `StateFlow`-Streams bereit.
- **Entkoppelte Kernlogik:** Chart-Skalierung, Kurven-Interpolation, Ersparnisberechnung, Status-Katalog und Widget-Layout-Entscheidungen sind in reinem Kotlin ohne Android-Framework-Abhängigkeiten umgesetzt und dadurch direkt per JUnit testbar.

## 🛠 Tech-Stack

- **Sprache & Runtime:** Kotlin, JDK 21
- **UI & Design:** Jetpack Compose, Material 3, Custom Canvas Drawing
- **Homescreen-Widget:** Jetpack Glance, WorkManager
- **Asynchronität:** Kotlin Coroutines & Flow
- **Tests & CI:** JUnit 4, GitHub Actions

## 📦 Build & Installation

- **JDK:** 21
- **Android Gradle Plugin:** 9.2+
- **minSdk:** 33 (Android 13+)
- **targetSdk:** 36 (Android 16)

```bash
./gradlew testDebugUnitTest assembleDebug --max-workers=2
```

Die App ist nach dem Klonen ohne API-Keys oder zusätzliche Konfigurationsdateien direkt baubar und lauffähig.

## 📊 Demo-Daten

Alle angezeigten Werte stammen aus `DemoSolarRepository.kt`:

- **Nennleistung:** 800 Wp
- **Tagesziel:** 2000 Wh (Referenzlinie im Chart)
- **Standort & Zeitzone:** London (`51.5074° N, 0.1278° W`, `Europe/London`)
- **Tagesverlauf:** Simulierte Leistungskurve in 5-Minuten-Auflösung
- **Ertragsprognose:** Synthetische 1-Stunden-Prognosekurve
- **Historie:** Beispielhafte Monats- und Jahreserträge
- **Netz-Referenzwerte:** `230.2 V` Netzspannung, `50.00 Hz` Netzfrequenz
- **Status-Katalog:** Generische Demo-Status (z. B. `S01` – Normalbetrieb, `I02` – Leistungsbegrenzung)

## 🧪 Unit-Tests

```bash
./gradlew testDebugUnitTest --max-workers=2
```

Abgedeckt sind unter anderem `SolarCalculator`, `ChartAxisScaler`, `SolarForecastCurve`, `MetricPopupCalculator`, `SavingsCalculator`, `SolarWidgetLogic` und `SystemStatus`.

## 📁 Projekt-Struktur

```text
io.github.solarappshowcase.app/
├── data/local/           # DemoSolarRepository, JSON-Cache
├── domain/model/         # SolarDashboardData, StatusCatalog, SystemStatus
├── domain/usecase/       # SolarCalculator, SavingsCalculator, MetricPopupCalculator
├── presentation/         # SolarViewModel, SolarUiState, RefreshPolicy
├── ui/components/        # Canvas-Charts, MetricCards, Hero-Szene
├── ui/screens/           # DashboardScreen, NightScreen, SettingsBottomSheet
├── ui/theme/             # Material-3-Farbpaletten, Typografie, Shapes
├── util/                 # TimeUtils (Europe/London), FormatUtils, Notifications
└── widget/               # Glance-Widget, WorkManager-Refresh
```

## 🌍 Lokalisierung & Zeitzone

- **Sprache:** Deutsch (`de`)
- **Zeitzone:** `Europe/London`

## 📄 Lizenz

Dieses Projekt steht unter der [MIT-Lizenz](LICENSE).
