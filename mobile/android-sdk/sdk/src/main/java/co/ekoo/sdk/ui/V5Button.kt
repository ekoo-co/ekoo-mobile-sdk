package co.ekoo.sdk.ui

import co.ekoo.sdk.model.EkooV5Config

/** A CSS `box-shadow`: outside the shape, or inside it (`inset`). */
internal data class V5Shadow(val color: V5Rgba, val blur: Double, val y: Double, val spread: Double = 0.0)

/** The part of the button a layer covers, as fractions of its box; [yPoints] is added to y (`top: 1.5px`). */
internal data class V5Frame(val x: Double, val y: Double, val width: Double, val height: Double, val yPoints: Double = 0.0)

/** A background layer of the button, over its whole box or a part of it (a `::before` / `::after`). */
internal data class V5Layer(val paint: V5Paint, val frame: V5Frame? = null, val ellipse: Boolean = false)

/** A ring drawn inside the button: a gradient stroke (glass) or a white stroke fading out (reflet). */
internal data class V5Ring(val paint: V5Paint, val width: Double, val inset: Double)

internal data class V5ButtonBorder(val color: V5Rgba, val width: Double)

/** How a design draws the play button (`.d-<design> .ekoo-widget-container-picture-button`). */
internal data class V5ButtonLook(
	/** Bottom first (a CSS background list reversed) */
	val layers: List<V5Layer>,
	val border: V5ButtonBorder?,
	val ring: V5Ring? = null,
	val shadows: List<V5Shadow>,
	/** Shadows at rest with the headset or the waves (glass), else [shadows] */
	val idleShadows: List<V5Shadow>? = null,
	val insets: List<V5Shadow>,
	val icon: V5Rgba,
	/** The icon at rest, as a fraction of the button (`--ic`) */
	val iconFraction: Double,
	/** Play and pause, as a fraction of the icon at rest */
	val playPauseFactor: Double = 1.0,
	/** The play triangle moved right by the ring's width; the headset glows */
	val glassIcon: Boolean = false
) {
	companion object {
		private val WHITE = V5Rgba.WHITE
		private val BLACK = V5Rgba.BLACK
		private val SLATE = V5Rgba(15 / 255.0, 23 / 255.0, 42 / 255.0)

		/** The look of [design], the config's vars over it */
		fun of(design: String, config: EkooV5Config, accent: V5Rgba, b: Double): V5ButtonLook {
			fun v(key: String) = config.variable(key)
			val button = V5Css.paint(v("button"))
			val icon = V5Css.color(v("icon"))
			val iconFraction = V5Css.fraction(v("buttonIconSize"))
			// The base rule: the vars' border, 0 by default
			val varBorder = (V5Css.length(v("buttonBorderWidth")) ?: 0.0).takeIf { it > 0 }
				?.let { V5ButtonBorder(V5Css.color(v("buttonBorder")) ?: V5Rgba.CLEAR, it) }
			val baseShadow = listOf(V5Shadow(BLACK.opacity(0.19), 6.0, 4.6))
			val compact = iconFraction ?: 0.42
			val compactPlay = 34.0 / 42

			return when (design) {
				"glass" -> V5ButtonLook(
					layers = listOf(
						V5Layer(
							button ?: V5Paint.linear(
								180.0,
								V5Rgba(234 / 255.0, 234 / 255.0, 234 / 255.0, 0.4) to 0.0,
								V5Rgba.hex(0xE8E6E8) to 1.0
							)
						)
					),
					border = varBorder,
					ring = V5Ring(
						V5Paint.linear(
							64.8,
							V5Rgba.hex(0xAFB0B0) to 0.096,
							WHITE to 0.308,
							WHITE to 0.555,
							V5Rgba.hex(0xDEDEDF) to 0.802
						),
						width = b / 48,
						inset = 0.0
					),
					shadows = listOf(V5Shadow(BLACK.opacity(0.19), 6.0, 4.6), V5Shadow(BLACK.opacity(0.07), 7.8, 8.4)),
					idleShadows = listOf(V5Shadow(BLACK.opacity(0.08), 8.0, 8.0)),
					insets = listOf(V5Shadow(WHITE.opacity(0.93), 0.68, -1.0), V5Shadow(WHITE.opacity(0.47), 1.0, 0.7)),
					icon = icon ?: accent,
					iconFraction = iconFraction ?: 0.5,
					glassIcon = true
				)
				"reflet" -> V5ButtonLook(
					layers = listOf(V5Layer(button ?: V5Paint.Solid(V5Rgba.hex(0x1E1E1E)))),
					border = varBorder,
					ring = V5Ring(
						V5Paint.linear(
							140.4,
							WHITE.opacity(0.82) to 0.127,
							V5Rgba.CLEAR to 0.425,
							V5Rgba.CLEAR to 0.724,
							WHITE.opacity(0.82) to 0.873
						),
						width = b / 70,
						inset = b / 48
					),
					shadows = baseShadow,
					insets = emptyList(),
					icon = icon ?: WHITE,
					iconFraction = iconFraction ?: 0.5
				)
				"liquid" -> {
					val fill = button ?: V5Paint.Solid(accent)
					V5ButtonLook(
						layers = listOf(
							V5Layer(fill),
							V5Layer(V5Paint.linear(180.0, WHITE.opacity(0.07) to 0.0, V5Rgba.CLEAR to 0.45, BLACK.opacity(0.1) to 1.0)),
							V5Layer(
								V5Paint.Radial(
									V5Radial.parse("ellipse 75% 30% at 50% 101%"),
									listOf(V5GradientStop(WHITE.opacity(0.24), 0.0), V5GradientStop(V5Rgba.CLEAR, 0.8))
								)
							),
							V5Layer(
								V5Paint.linear(180.0, WHITE.opacity(0.06) to 0.0, V5Rgba.CLEAR to 0.45, WHITE.opacity(0.05) to 1.0),
								frame = V5Frame(0.0, 0.0, 1.0, 0.75)
							),
							V5Layer(
								V5Paint.Radial(
									V5Radial.parse("ellipse 100% 90% at 50% 25%"),
									listOf(
										V5GradientStop(WHITE.opacity(0.36), 0.0),
										V5GradientStop(WHITE.opacity(0.08), 0.62),
										V5GradientStop(V5Rgba.CLEAR, 1.0)
									)
								),
								frame = V5Frame(0.18, 0.07, 0.64, 0.28),
								ellipse = true
							)
						),
						border = V5ButtonBorder(WHITE.opacity(0.66), 1.0),
						shadows = listOf(
							V5Shadow(fill.firstColor.opacity(0.2), 18.0, 6.0, -2.0),
							V5Shadow(BLACK.opacity(0.14), 6.0, 2.0)
						),
						insets = listOf(V5Shadow(WHITE.opacity(0.25), 5.0, 1.0), V5Shadow(WHITE.opacity(0.16), 5.0, -2.0)),
						icon = icon ?: WHITE,
						iconFraction = compact,
						playPauseFactor = compactPlay,
						glassIcon = true
					)
				}
				"glossy" -> {
					val glossy = (button ?: V5Paint.Solid(accent)).firstColor
					V5ButtonLook(
						layers = listOf(
							V5Layer(
								V5Paint.Radial(
									V5Radial.parse("95% 80% at 50% 105%"),
									listOf(
										V5GradientStop(mix(glossy, WHITE, 0.75), 0.0),
										V5GradientStop(glossy, 0.52),
										V5GradientStop(mix(glossy, BLACK, 0.62), 1.0)
									)
								)
							),
							V5Layer(
								V5Paint.linear(180.0, WHITE.opacity(0.44) to 0.0, WHITE.opacity(0.06) to 0.8, V5Rgba.CLEAR to 1.0),
								frame = V5Frame(0.1, 0.0, 0.8, 0.46, yPoints = 1.5),
								ellipse = true
							)
						),
						border = V5ButtonBorder(WHITE.opacity(0.22), 1.0),
						shadows = listOf(V5Shadow(BLACK.opacity(0.28), 16.0, 6.0, -2.0)),
						insets = listOf(V5Shadow(WHITE.opacity(0.55), 1.0, 1.0), V5Shadow(BLACK.opacity(0.38), 6.0, -3.0)),
						icon = icon ?: WHITE,
						iconFraction = compact,
						playPauseFactor = compactPlay
					)
				}
				"satin" -> V5ButtonLook(
					layers = listOf(
						V5Layer(V5Paint.linear(145.0, WHITE to 0.0, V5Rgba.hex(0xE7ECF2) to 0.48, V5Rgba.hex(0xCFD7E2) to 1.0))
					),
					border = V5ButtonBorder(WHITE.opacity(0.9), 1.0),
					shadows = listOf(V5Shadow(SLATE.opacity(0.12), 12.0, 4.0)),
					insets = listOf(V5Shadow(WHITE.opacity(0.95), 2.0, 1.5), V5Shadow(SLATE.opacity(0.14), 4.0, -2.0)),
					icon = icon ?: accent,
					iconFraction = compact,
					playPauseFactor = compactPlay
				)
				"matte" -> V5ButtonLook(
					layers = listOf(
						V5Layer(button ?: V5Paint.Solid(accent)),
						V5Layer(V5Paint.linear(180.0, WHITE.opacity(0.14) to 0.0, WHITE.opacity(0.0) to 1.0))
					),
					border = varBorder,
					shadows = listOf(V5Shadow(BLACK.opacity(0.14), 8.0, 2.0)),
					insets = listOf(V5Shadow(WHITE.opacity(0.22), 0.0, 1.0)),
					icon = icon ?: WHITE,
					iconFraction = compact,
					playPauseFactor = compactPlay
				)
				"glassmorphism" -> V5ButtonLook(
					layers = listOf(V5Layer(V5Paint.linear(145.0, WHITE.opacity(0.72) to 0.0, WHITE.opacity(0.28) to 1.0))),
					border = varBorder,
					shadows = listOf(V5Shadow(SLATE.opacity(0.12), 12.0, 4.0)),
					insets = listOf(V5Shadow(WHITE.opacity(0.9), 1.0, 1.0)),
					icon = icon ?: accent,
					iconFraction = iconFraction ?: 0.5
				)
				"flat" -> {
					val width = V5Css.length(v("buttonBorderWidth")) ?: 1.0
					V5ButtonLook(
						layers = listOf(V5Layer(button ?: V5Paint.Solid(V5Rgba.hex(0x1E1E1E)))),
						border = if (width > 0) V5ButtonBorder(V5Css.color(v("buttonBorder")) ?: V5Rgba.hex(0xF5F5F5), width) else null,
						shadows = emptyList(),
						insets = emptyList(),
						icon = icon ?: WHITE,
						iconFraction = iconFraction ?: 0.5
					)
				}
				else -> V5ButtonLook(
					layers = listOf(V5Layer(button ?: V5Paint.Solid(V5Rgba.hex(0x1E1E1E)))),
					border = varBorder,
					shadows = baseShadow,
					insets = emptyList(),
					icon = icon ?: WHITE,
					iconFraction = iconFraction ?: 0.5
				)
			}
		}

		/**
		 * The sticky bubble (`.ekoo-bubble`, 72 wide): the design's background and border like the button, but no
		 * base shadow, glass's own shadows, a light grey icon on the dark designs, 36.7 wide whatever the design
		 */
		fun bubble(design: String, config: EkooV5Config, accent: V5Rgba): V5ButtonLook {
			val size = 72.0
			fun v(key: String) = config.variable(key)
			var look = when (design) {
				"glass" -> of(design, config, accent, size).copy(
					shadows = listOf(V5Shadow(BLACK.opacity(0.07), 11.65, 12.7)),
					insets = listOf(V5Shadow(WHITE.opacity(0.93), 1.0, -1.5), V5Shadow(WHITE.opacity(0.47), 1.5, 1.0))
				)
				"reflet" -> of(design, config, accent, size).copy(shadows = emptyList())
				// `.d-flat` styles the in-page button only: the bubble keeps the base rule
				"flat" -> of("default", config, accent, size).copy(shadows = emptyList())
				else -> of(design, config, accent, size)
			}
			if (design in listOf("reflet", "flat", "glossy", "satin")) look = look.copy(icon = V5Css.color(v("icon")) ?: V5Rgba.hex(0xDCDCDC))
			val iconSize = V5Css.length(v("buttonIconSize")) ?: V5Css.fraction(v("buttonIconSize"))?.let { it * size } ?: 36.7
			return look.copy(idleShadows = null, iconFraction = iconSize / size, playPauseFactor = 1.0)
		}

		/** `color-mix(in srgb, a k, b)` */
		fun mix(a: V5Rgba, b: V5Rgba, k: Double) =
			V5Rgba(a.r * k + b.r * (1 - k), a.g * k + b.g * (1 - k), a.b * k + b.b * (1 - k), a.a * k + b.a * (1 - k))
	}
}
