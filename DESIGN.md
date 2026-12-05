# MindPulse Design System (`DESIGN.md`)

> **Design Note:** Stitch MCP was not connected in this execution environment, so all Neo-Swiss Digital Wellbeing design tokens, typography metrics, state transitions, custom Canvas mascot specs, and component guidelines were authored directly to match the Step 1 specification cleanly in code (`ui/theme/*`, `ui/components/*`, and `widget/*`).

---

## 1. Visual Philosophy — Neo-Swiss Digital Wellbeing
Inspired by **Apple Health**, **Teenage Engineering**, and **Opal**:
- Crisp architectural layout with generous breathing room (`20dp` horizontal screen padding, `16dp` vertical card rhythm).
- High-contrast typography paired with restrained hairline `1dp` borders (`#E5E7EB`) instead of heavy shadows.
- **Strict Exclusions:** Zero purple/pink neon gradients, zero generic dark-mode sci-fi glow clutter, zero cramped multi-column micro-text cards, zero external avatar image URLs.

---

## 2. Color Tokens

### Light Palette (Default Neo-Swiss Alabaster)
| Token | Hex | Role |
|---|---|---|
| `Canvas` (`background`) | `#F8F9FA` | Warm alabaster primary screen backdrop |
| `CardSurface` (`surface`) | `#FFFFFF` | Pure white elevated cards & sheets |
| `SurfaceSubtle` (`surfaceVariant`) | `#F1F5F9` | Pill tracks, progress backgrounds, secondary chips |
| `BorderHairline` (`outline`) | `#E5E7EB` | Crisp `1dp` card & divider borders |
| `InkPrimary` (`onBackground`) | `#111827` | Deep obsidian primary copy & numerals |
| `InkSecondary` (`onSurfaceVariant`) | `#6B7280` | Muted slate labels & helper captions |
| `CobaltPrimary` (`primary`) | `#2563EB` | Electric cobalt CTAs & active navigation |
| `CobaltTint` | `#EFF6FF` | Soft cobalt selection & info badge surface |

### Dark Slate Palette (Optional User Preference)
| Token | Hex | Role |
|---|---|---|
| `CanvasDark` | `#0F172A` | Clean slate backdrop |
| `CardSurfaceDark` | `#1E293B` | Elevated slate cards |
| `SurfaceSubtleDark` | `#283548` | Track & chip background |
| `BorderHairlineDark` | `#334155` | `1dp` hairline card border |
| `InkPrimaryDark` | `#F8FAFC` | Crisp white primary text |
| `InkSecondaryDark` | `#94A3B8` | Slate secondary text |

### NeuroCore State Semantics
| State | Progress Range | Primary Hex | Soft Container Hex | Label |
|---|---|---|---|---|
| **Fresh / Sharp** | `0% – 39%` | `#10B981` | `#ECFDF5` | `"Brain Sharp"` |
| **Strained / Foggy** | `40% – 74%` | `#F59E0B` | `#FFFBEB` | `"Getting Foggy"` |
| **Cracking / Overloaded** | `75% – 99%` | `#F97316` | `#FFF7ED` | `"Overloaded"` |
| **Fried / Locked** | `100%+` | `#EF4444` | `#FEF2F2` | `"Fried • Locked"` |

---

## 3. Shape, Spacing & Tactile Physics
- **Screen Padding:** `20.dp` horizontal (`WindowInsets.safeDrawing` aware).
- **Card Spacing:** `16.dp` vertical gap between cards, `12.dp` horizontal gap in strips.
- **Squircle Cards:** `RoundedCornerShape(20.dp)` with `BorderStroke(1.dp, colors.border)`.
- **Pills & Chips:** `RoundedCornerShape(50)` (`CircleShape`).
- **Minimum Touch Target:** `48.dp` height/width on all buttons, switches, chips, and icon actions.
- **Tactile Press Physics:** Interactive cards and primary buttons animate `animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.7f, stiffness = 500f))` paired with `LocalHapticFeedback`.
- **Tabular Numerals:** All counters, percentages, streaks, and timers use `fontFeatureSettings = "tnum"` so digits never jitter while incrementing live.

---

## 4. Custom Vector Mascot: **NeuroCore**
Rendered natively in Jetpack Compose `Canvas` (`NeuroCoreMascot.kt`) and mirrored for Home Screen Widgets (`NeuroCoreBitmapRenderer.kt`):
- Layered geometric neural-prism / stylized orb surrounded by a rhythmic concentric energy ring and neural node dots.
- **Fresh (0–39%):** Smooth breathing aura pulse (`1.0f -> 1.07f`), bright emerald core `#10B981`, alert round eyes with cheerful specular glints, subtle upward smile arc.
- **Strained (40–74%):** Warm amber `#F59E0B`, gentle sway tilt (`±3°`), half-lidded tired eyelids, flat mouth line, 3 tiny orbiting static sparks.
- **Cracking (75–99%):** Coral orange `#F97316`, micro jitter oscillation, visible dark hairline fracture paths radiating across the prism shell, spiraling/mismatched dizzy eyes, wavy mouth.
- **Fried (100%+):** Crimson `#EF4444`, deep fractured shell, `X`-shaped eyes, rising stylized smoke wisps above the crown, protective shield ring around perimeter.

---

## 5. Built-In Geometric Avatars (8 Vectors)
Rendered locally via Compose `Canvas` (`AvatarBadge.kt`) with distinct geometric emblems and Neo-Swiss palette pairs:
1. `ORBIT` — Cobalt concentric rings & satellite dot
2. `PRISM` — Emerald faceted triangle prism
3. `HEX` — Amber chamfered hexagon core
4. `WAVE` — Teal dual harmonic wave arcs
5. `SPARK` — Indigo 4-point precision star
6. `LOTUS` — Coral layered geometric petals
7. `PULSE` — Crimson/Slate ECG pulse bar
8. `MONOLITH` — Obsidian & white Swiss brutalist grid
