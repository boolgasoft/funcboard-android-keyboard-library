# Funcboard

[![Build](https://github.com/boolgasoft/funcboard-android-keyboard-library/actions/workflows/build.yml/badge.svg)](https://github.com/boolgasoft/funcboard-android-keyboard-library/actions/workflows/build.yml)

An on-screen keyboard for Android apps that **control a computer**: remote desktop, PC remote,
SSH terminal. It is not a phone keyboard: it **sends keys, not just text** -- Ctrl, Alt, Win,
Esc, F1 to F12, the arrows, shortcuts such as Ctrl + C -- in the scripts of the world. A
**Jetpack Compose** component (Compose Multiplatform) to put in your own application, not a
system keyboard (IME).

<p align="center">
  <img src="docs/images/keyboard-aurora.png" width="540" alt="The keyboard in the Aurora look: glowing outlines from cyan to violet, the popup of variants open">
</p>

**Skinnable**: colours of the keys and of their states, outlines whose colour runs across the
keyboard, a glow, the corners, the spacing, the font (see [Look](#look)). Above, the demo's
*Aurora* look. In daily use as the keyboard of
[DRISS](https://github.com/boolgasoft/driss-remote-control-keyboard-mouse), your Android phone
as the keyboard and mouse of your computer.

**Free and open source** (Apache 2.0): use it in any application, commercial or closed source
included; keep the license and the notices.

<p align="center">
  <img src="docs/images/keyboard-hindi.png" width="270" alt="The Hindi layout">
  <img src="docs/images/keyboard-russian-variants.png" width="270" alt="The Russian layout, with the variants of a long press">
  <img src="docs/images/keyboard-special-panel.png" width="270" alt="The special panel: Esc, Tab, Insert, Delete, arrows, F1 to F12">
</p>

- **103 layouts** and 79 symbols panels, from the layouts of Android's AOSP keyboard;
- **modifiers** as on a physical keyboard: Ctrl + C, Shift + arrows, Caps Lock, a modifier sent
  alone;
- **long press** for variants, then slide to one and release (optional); a **bubble** that shows
  each key sent, Alt + F4 included (optional); **repeat** on held keys, **capitals** in the language of the
  layout, not of the phone;
- **dimmed keys** when your application says what it can type (optional);
- **your look**: colours of keys, states and popup; outlines whose colour can run across the
  keyboard (a gradient from one edge to the other), with a glow; your font;
- written in **Compose Multiplatform**, its engine in pure **Kotlin Multiplatform**; Android
  only for now.

## Languages and scripts

**103 keyboard layouts in 73 languages**: the Latin, Cyrillic, Greek, Armenian and Georgian
scripts; the **right-to-left** scripts (Arabic, Persian, Urdu, Kurdish, Hebrew); the **scripts of
India** (Devanagari, Bengali, Gujarati, Tamil, Telugu, Kannada, Malayalam); Thai, Lao, Khmer,
and Korean (hangul).

Capitals, variants and hints follow the language of the layout; the layout names are given in
the language you choose.

<details>
<summary>The 73 languages</summary>

Afrikaans, Albanian, Arabic, Armenian, Azerbaijani, Basque, Belarusian, Bengali, Bulgarian,
Catalan, Central Kurdish (Sorani), Church Slavonic, Croatian, Czech, Danish, Dutch, English,
Esperanto, Estonian, Finnish, French, Galician, Georgian, German, Greek, Gujarati, Hawaiian,
Hebrew, Hindi, Hungarian, Icelandic, Indonesian, Italian, Kannada, Kazakh, Khmer, Korean,
Kyrgyz, Lao, Latvian, Lithuanian, Macedonian, Malay, Malayalam, Marathi, Mongolian, Nepali,
Norwegian Bokmål, Persian, Polish, Portuguese, Romanian, Russian, Sakha (Yakut), Serbian,
Slovak, Slovenian, Spanish, Swahili, Swedish, Tagalog, Tajik, Talysh, Tamil, Telugu, Thai,
Turkish, Ukrainian, Urdu, Uzbek, Vietnamese, Welsh, Zulu.

Some have several layouts: French (AZERTY, BÉPO, Ergo-L, Canadian and Swiss QWERTY/QWERTZ),
English (US, UK, India, and Shavian), Bengali, Hindi, Nepali, Serbian, Turkish…
</details>

Status: **0.x, the API may still change.** Maintained on spare time: issues and pull requests are read, but answers may take a while.

## Get it

From JitPack, which builds it from the tags of this repository:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

// build.gradle.kts of your Android app
dependencies {
    implementation("com.github.boolgasoft.funcboard-android-keyboard-library:funcboard-compose:0.5.0")
}
```

`funcboard-compose` brings `funcboard`, the engine. It needs **Android 6.0** (API 23) or later.
Building it yourself: [`BUILD.md`](BUILD.md).

## Modules

| Module | Folder | Contents |
|---|---|---|
| `:funcboard` | `sources/funcboard/` | the engine: layouts, modifiers, what a press means. Pure Kotlin Multiplatform, no user interface |
| `:funcboard-compose` | `sources/funcboard-compose/` | the keyboard on the screen, and the layout files |
| `:funcboard-layouts` | `sources/funcboard-layouts/` | the layout files alone, in a plain jar, for tools and tests on the JVM |
| `:funcboard-demo` | `samples/funcboard-demo/` | a small application using it |

## Use

```kotlin
val keyboard = remember { FuncboardState() }

LaunchedEffect(keyboard) {
    keyboard.setOnKeyboardListener(object : OnKeyboardListener {
        override fun onCharacter(codePoint: Int, modifiers: Int) { /* a character typed */ }
        override fun onSpecialKey(keyName: String, modifiers: Int) { /* "enter", "left", "f5"... */ }
        override fun onModifiersAlone(modifiers: Int) { /* Ctrl held long, alone */ }
        override fun onModeKey(keyName: String) { /* "letters", "symbols", "panel": show that panel */ }
    })
    val letters = KeyboardLoader.load(FuncboardLayouts.source, "layout-azerty-fr", null)
    keyboard.show(letters, letters.language)
}

Funcboard(keyboard, Modifier.fillMaxWidth())
```

`modifiers` holds `KeyModifiers` flags. Shift is in the character itself (a capital); on a special
key, it is in the flags.

Reading a file is a suspending call: Android's main thread stays free. The whole of it, panels
and layout choice included, is in
[`MainActivity.kt`](samples/funcboard-demo/src/main/java/boolgasoft/funcboard/demo/MainActivity.kt).

Optional, through `FuncboardState`:

- `settings`: height (a share of the screen), long press delay, vibration, and `keyPreview`, off by
  default: a bubble above the keyboard shows each key once sent, with its modifiers (Alt + F4), or
  what a long press has just sent (Esc from Tab, Alt alone). It shows the passwords typed too: let
  the user turn it off. `slideToVariant`, off by default too: a long press lights the key's hint
  above the finger and the release sends it; slide to send another variant, or under the key to send
  nothing. When off, the popup of variants stays open, to be tapped;
- `setAvailableCharacters`: the keys your application cannot type are dimmed;
- `setImeSwitch`: a long press on the space bar switches an input method;
- `armedModifiers`, `consumeModifiers`: the modifiers armed for the next key, for something your
  application sends itself (Ctrl + a mouse click), then released;
- `dottedCircle`: false shows a combining mark (a Thai tone, a Hindi vowel sign) alone, without the
  dotted circle that stands for its letter; `KeyboardDef.circledMark()` tells whether a layout has
  any, null if not;
- `onVibrate`, a parameter of `Funcboard`: the keyboard says when and how long, you vibrate;
  `keyVibrationMs` lengthens a key's vibration, for phones that do not feel the short one.

An application with classic views puts it in a `ComposeView`. With `keyPreview`, give the view that
holds it `android:clipChildren="false"`: the bubble is drawn above the keyboard.

### Look

`Funcboard` takes a style for each kind of key, one for the popup of variants, dimensions
and a font. Without them, `FuncboardDefaults`: light keys, violet when pressed or armed, orange
when locked or long pressed. To change some of them:

```kotlin
Funcboard(keyboard, Modifier.fillMaxWidth().background(Color(0xFF010A37)),
    letters = FuncboardDefaults.letters().copy(
        background = Color(0xFFA7ABB1), content = Color(0xFF010A37)),
    functions = FuncboardDefaults.functions().copy(
        background = Color(0xFFA4CB05), content = Color(0xFF010A37)),
    contentPadding = PaddingValues(4.dp),
    cornerRadius = 8.dp)
```

Each colour goes with the colour of what is drawn on it (`background` and `content`, `pressed`
and `pressedContent`...).

| Parameter | Options | For |
|---|---|---|
| `letters` | `background`, `pressed`, `hint` | the keys that type a character; their long press opens the variants |
| `functions` | `background`, `pressed`, `hint` | the keys that do something (Shift, Ctrl, arrows, Enter, space...), and every key of a panel |
| | `armed` | a modifier armed for the next key only, the second page of a panel |
| | `locked` | a modifier held until pressed again (Caps Lock) |
| | `longPressed` | a key whose long press did something (Ctrl sent alone, Esc from Tab, another panel...), while the finger stays on it; `locked` when not given |
| | `outline` | a line around the keys of that kind (a `KeyOutline`); none by default |
| `popup` | `background`, `key`, `pressed` | the popup of variants: a small keyboard, one key per variant, spaced and rounded as the keys |
| | `border` | a line around the popup (a `BorderStroke`); none by default |
| | `glow` | a halo around the border; none by default |
| | `keyOutline` | a line around each variant (a `KeyOutline`), its brush laid over the popup; none by default |
| `contentPadding` | | the space between the keyboard's edges and its keys (none by default) |
| `keySpacing` | | the space between two keys and between two rows, in the popup too (4 dp). Only seen: the keys are touched without a gap, a tap in a space goes to the key next to it |
| `cornerRadius` | | the corners of every key, the popup's included (4 dp) |
| `keyTextScale` | | the size of the keys' text, against the one that follows their height (1: as is); for a setting of your own |
| `fontFamily` | | the font of the keys, their hints and the variants; the system's by default |
| `letterShift` | | how far below the middle of its key a label or an icon is drawn, as a share of the key's height, when the key has a sign at its top (0.08 by default; 0: in the middle); keys without a sign and variants stay in the middle |

**The keys' text follows their height**: 45% of it, 12 sp at least, and Android's font size
counts. A taller keyboard (a tablet, a higher `settings.heightPercent`) has a larger text; the hints and
the popup of variants follow.

`hint` is the small sign in the corner of a key: top right on a letter (another character it
gives), top left on a function key (Esc on Tab, the panel of a long press). Every key with
variants has one, and the popup starts with it. A panel shows as many different ones as possible:
when two keys type `@`, the one that types nothing else shows it, and a sign is repeated only on a
key that has nothing else to show.

**Outlines.** A `KeyOutline` has a `width`, a `glow` (a halo around the line, as wide on each
side; keep it within half of `keySpacing`; the keyboard leaves it room along its edges) and a
`brush`, a `KeyboardBrush`: given where a key is, the paint it is drawn with.
`KeyboardBrush.solid(color)` is the same colour on every key;
`KeyboardBrush.horizontal(colors)` spreads a gradient from the keyboard's left edge to its right
edge, each key taking the part under it. Your own `KeyboardBrush` gets each key's bounds and the
keyboard's size:

```kotlin
val lOutline = KeyOutline(width = 1.5.dp, glow = 2.dp,
    brush = KeyboardBrush.horizontal(listOf(Color(0xFF3FDDF0), Color(0xFFC46CF2))))
Funcboard(keyboard,
    letters = FuncboardDefaults.letters().copy(outline = lOutline),
    functions = FuncboardDefaults.functions().copy(outline = lOutline),
    popup = FuncboardDefaults.popup().copy(keyOutline = lOutline),
    keySpacing = 7.dp, cornerRadius = 8.dp)
```

The demo's *Aurora look* (`samples/funcboard-demo`) is a whole example: the picture at the top
of this page.

The space between and around the keys is the background you give the keyboard (its `Modifier`,
or the view around it). The keyboard offers no choice of look to the person using your
application: that choice, if you want one, belongs to your settings.

## Layouts

`LayoutCatalog.load` lists them, with their names in the language you give.
[`sources/funcboard/tools/FORMAT.md`](sources/funcboard/tools/FORMAT.md) describes the files;
`sources/funcboard/tools/layout-converter/` makes them.
Your own `LayoutSource` can read yours from anywhere. Loaded with
`KeyboardLoader.settingsOf("platformMac")`, a layout has Command in place of Ctrl.

## Run the demo

From the root of the repository (see [`BUILD.md`](BUILD.md)):

```bash
./gradlew :funcboard-demo:installDebug
```

## License

Apache License 2.0. The layouts derive from SimpleKeyboard and AOSP LatinIME (Apache 2.0), the
icons are Material Symbols (Google, Apache 2.0).
