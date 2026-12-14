# Structure

Packages are named for a capability, never for a layer. `data/`, `model/` and `ui/` all carry the same
five capabilities, so a feature is visible in one column instead of scattered across three trees.

```
me/damon/glasshome/
├── GlassHomeApplication.kt        Application
├── AppContainer.kt                composition root: builds every repository once
│
├── ui/                            screens and the widgets only they draw
│   ├── home/  apps/  wallpapers/  settings/  diagnostics/  photos/
│   ├── GlassPillView.kt  GlassPillController.kt  CornerLinks.kt  Motion.kt
│   └── GlyphIcons.kt  IconLibrary.kt
│
├── data/                          one package per capability
│   ├── apps/          AppScanner, AppOrder, AppVisibility
│   ├── wallpaper/     LocalAlbum, AlbumChoices, ShuffleSettings, WallpaperStore,
│   │                  WallpaperLibrary, WallpaperRepository, WallpaperCache,
│   │                  WallpaperManifest, CloudWallpaperClient
│   ├── cloud/         B2Config, B2PhotoService, S3B2Client, PhotoResizer, PhotoManagerError
│   ├── home/          HomeRepository, HomeSettings
│   ├── settings/      RemoteButtons
│   └── diagnostics/   SystemStatsReader
│
├── model/                         the same five capabilities, data only
│   ├── home/          Appearance, HomeState, LayoutMode, PillMaterial, IconStyle
│   ├── apps/          AppEntry, AppSorter
│   ├── wallpaper/     WallpaperPhoto, WallpaperAlbum, WallpaperState, ShuffleInterval, AlbumSlot
│   ├── settings/      ButtonAction
│   └── diagnostics/   SystemStats
│
└── ext/                           Kotlin extensions with no knowledge of a screen
```

## Placement

| The file | Goes in | Why |
|---|---|---|
| A screen, its adapter, its row builders | `ui/<capability>/` | drawn by one screen, or by that screen's parts |
| A widget more than one screen draws | `ui/` | the pill, the corner links, motion, the glyph mask |
| A data class describing one capability | `model/<capability>/` | the shape the screens and the storage agree on |
| Reads or writes preferences or files | `data/<capability>/` | the device's storage, one package per owner |
| Talks to another machine (B2, S3, HTTP) | `data/cloud/` | volatile, externally owned, replaces without touching a screen |
| Builds the state a screen renders | `data/<capability>/*Repository` | one repository per capability |
| Extension on a platform type | `ext/` | reusable, screen-agnostic |
| Wires everything together | `AppContainer.kt` | the only file allowed to know every capability |

A file that fits no row means the design is wrong, not that the table needs a new row.

## Dependency rules

```
ui/<capability>  →  data/<capability>  →  model/<capability>
       ↘                  ↓                    ↗
            ui/ (shared widgets), ext/
```

- `ui/*` may import any `data/*` it renders. It may not import another screen's widgets.
- `data/<capability>` may import its own `model/`, its own `data/` package, and `ext/`.
- A repository may compose storage from other capabilities — `HomeRepository` reads `AppScanner`,
  `AppOrder` and `AppVisibility` because the home screen is one state built from both. Nothing below a
  repository may do that: a storage class imports only its own package.
- `data/cloud` owns the Backblaze stack and the album manifest. `data/wallpaper` reads that manifest;
  that is the one allowed cross-capability import, and it points one way.
- `model/` imports nothing from `data/` or `ui/`. It is the only package safe to use from a test
  without Robolectric.
- `AppContainer.kt` is the composition root. Nothing else constructs a repository.

## Naming

- A package name is a noun for the capability: `wallpaper`, not `wallpapers` or `wallpapering`.
- One type per file; the file is named after the type.
- A class holds one reason to change. Past ten functions, the class is doing two jobs — split it.
  detekt enforces this (`complexity.TooManyFunctions`), so the rule is the build, not this sentence.
- No `core/`, `common/`, `shared/`, `utils/` or `helpers/`. A name that fits anything explains nothing.
- Class names say what the thing *is*: `AlbumChoices`, `ShuffleSettings`, `WallpaperLibrary`. Verbs
  belong to functions.

## Testing

`launcher/app/src/test/` mirrors the main source tree, package for package. A test that needs a real
television lives in `androidTest/` and is driven by `./gradlew tvTest`.
