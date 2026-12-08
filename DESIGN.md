# MindPulse Design System (`DESIGN.md`)

> **Design Note:** Stitch MCP was not connected in this execution environment, so all Neo-Swiss Digital Wellbeing design tokens, typography metrics, state transitions, animated character avatars, and component guidelines were authored directly to match the Step 1 specification cleanly in code (`ui/theme/*`, `ui/components/*`, and `widget/*`).

---

## 1. Visual Philosophy — Neo-Swiss Digital Wellbeing
Inspired by **Apple Health**, **Teenage Engineering**, and **Opal**:
- Crisp architectural layout with generous breathing room (`20dp` horizontal screen padding, `16dp` vertical card rhythm).
- High-contrast typography paired with restrained hairline `1dp` borders (`#E5E7EB`) instead of heavy shadows.
- Smooth `Crossfade` bottom-tab switching (`200ms`), horizontal slide + fade `NavHost` route transitions, animated hero counters (`animateIntAsState`), and `0.97f` tactile press spring physics.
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

### NeuroCore 4-State Semantic Tokens
| State | Progress Range | Primary Hex | Soft Container Hex | Label |
|---|---|---|---|---|
| **Fresh / Sharp** | `0% – 39%` | `#10B981` | `#ECFDF5` | `"Brain Sharp"` |
| **Strained / Foggy** | `40% – 74%` | `#F59E0B` | `#FFFBEB` | `"Getting Foggy"` |
| **Cracking / Overloaded** | `75% – 99%` | `#F97316` | `#FFF7ED` | `"Overloaded"` |
| **Fried / Locked** | `100%+` | `#EF4444` | `#FEF2F2` | `"Fried • Locked"` |

---

## 3. Custom Mascot (`NeuroCoreMascot`) & 8 Cute Animated Avatars (`AvatarBadge`)

### **NeuroCore**
Rendered natively in Jetpack Compose `Canvas` (`NeuroCoreMascot.kt`) and mirrored for Home Screen Widgets (`NeuroCoreBitmapRenderer.kt`):
- Layered crystal hexagon neural orb with soft radial shading, glossy upper facet highlight, pulsing outer aura ring, 3 orbiting neural nodes, and **interactive tap-to-poke** spring squish + tilt + haptic tick.
- **Fresh:** Natural periodic eye blinking, glossy pupils, rosy cheek blushes, cheerful smile.
- **Strained:** Gentle sway tilt, half-lidded eyes, animated falling sweat drop, subtle static sparks.
- **Cracking:** Hairline surface fractures, spinning dizzy pupil, micro-jitter, wavy mouth.
- **Fried:** Deep fractures, `X`-eyes, rising animated steam wisps, protective shield ring.

### **8 Cute Animated Companion Avatars (`AvatarBadge.kt` & `AvatarBitmapRenderer.kt`)**
Each character animates with staggered periodic eye blinking, gentle idle floating bobbing, twinkling corner accent, and spring press bounce:
1. `MOCHI` — **Mochi** (*Cloud Spirit*, Emerald `#10B981`)
2. `PIP` — **Pip** (*Sprout Fox*, Coral Orange `#F97316`)
3. `BOBA` — **Boba** (*Cozy Bear*, Violet `#8B5CF6`)
4. `KIBO` — **Kibo** (*Mini Bot*, Electric Cobalt `#2563EB`)
5. `LUMI` — **Lumi** (*Crystal Owl*, Teal `#0D9488`)
6. `NOVA` — **Nova** (*Star Sprite*, Amber `#F59E0B`)
7. `ZUZU` — **Zuzu** (*Playful Cat*, Rose `#E11D48`)
8. `SORA` — **Sora** (*Zen Panda*, Obsidian `#1E293B`)

---

## 4. Floating Orb Pill Hub, Micro-Reminders & Thermal Scroll Receipt (`v1.3.0`)

- **NeuroCore Orb Badge (`FloatingOverlayManager.kt`):**
  - Compact circular frosted orb (`#E817191E` fill, `2dp` state-colored border) with overlapping warm-alabaster count badge (`#FFFDF7`), continuous gentle breathing pulse (`1.0f -> 1.045f`), fatigue micro-shiver in `Cracking`/`Fried`, and squish-bounce increment pop.
- **Micro-Reminder Speech Bubbles:**
  - Obsidian capsule (`#F2161614`, `18dp` radius) sliding in smoothly below the orb on real milestones (every 5 reels, 40%/75%/90%/100% thresholds, rival overtakes, and late-night scrolling).
- **3-Tab Interactive Pill Hub (`Metrics` | `Receipt` | `Battles`):**
  - Dark frosted modal (`#F8161614` canvas, `#22221F` surface tiles, `#2C2C29` `1dp` border).
  - **Metrics Tab:** 2×2 Live Metrics Matrix (`Watch Time`, `Focus Score`, `Yearly Pace`, `Streak`), 4-platform live breakdown strip, instant `Freeze 30m`, and `1 hr / 24 hr` counter snooze.
  - **Thermal Receipt ("Today's Bill"):** Cream paper (`#FAF7F0`) with sawtooth serrated bottom edge, dashed monospace rules, platform breakdown, solid total rule, annual pace projection, `"NO REFUNDS."`, tilted dynamic rubber stamp, warm-gold **`Lock reels from tomorrow`** (`#FCD39D` / `#1A140B`), and high-DPI PNG share (`ReceiptBitmapRenderer.kt`).
