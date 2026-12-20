# Controlatron — Menu & Settings Override

This page override wins over the generic MASTER.md recommendation for the
in-app dashboard. The app is a performance tool, not a marketing page, so the
3D/hyperrealism direction is intentionally rejected (high render cost).

## Direction

- **Style:** OLED Dark + Minimal Swiss. Deep surfaces, one accent, no glow
  spam, no decorative blur, no 3D assets.
- **One primary action:** PLAY. PAIR, MOVE CONTROLS and SETTINGS are secondary
  cards with equal weight.
- **Icons:** vector only (play, link, gamepad, sliders, move, bolt). No emoji.
- **Type:** Android system sans (Roboto); headings sans-serif-medium, body
  sans-serif; 12/14/16/18/22/32 scale.
- **Spacing:** 8dp rhythm; 24–32dp card padding; 16dp between cards.
- **Touch:** cards and buttons >=48dp; 10dp gaps; press feedback within 100ms.
- **Safe area:** root WindowInsets; no tappable content under notch/gesture bar.
- **Contrast:** body text >=4.5:1; status uses text + dot, never color alone.

## Motion tokens

| Token | Value |
|---|---|
| enter panel | fade + 3.5% rise, 260ms, decelerate |
| exit panel | fade + 2.5% drop, 170ms, accelerate |
| card stagger | 40ms per card, 260ms, decelerate |
| card press | scale 0.975, 90ms down / 140ms up |
| reduced motion | ValueAnimator.areAnimatorsEnabled() false -> final state |

Never animate width/height; only alpha/translation/scale. Exit faster than
enter. Keep one primary action per screen.

## Palette (Ocean theme used in the screenshots)

- Background: #071A24
- Panel: #102A38
- Card: #14323C
- Accent: #32D7C8
- Text: #F4F7FF
- Muted: #8FA6B2

Other themes use the same semantic roles with their own accent.
