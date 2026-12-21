package co.ekoo.sdk.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/**
 * The web widget 4.0.0 icons, as SVG path data copied from `widget-4.0.0-standalone.js`
 * (`.ekoo-player-img.*` masks, `.ekoo-icon-book-open`, the hook chevron), so mobile draws the same shapes.
 */
/** [origin]: the viewBox's top-left corner, when it is not 0 0 */
internal class WidgetIconDefinition(
	val viewBox: Size,
	val paths: List<String>,
	val origin: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero
)

internal object WidgetIcons {
	val speaker = WidgetIconDefinition(
		Size(30f, 33f),
		listOf("M20.406 31.64V1.39A1.406 1.406 0 0 0 18.985.015c-.322 0-.634.115-.88.326L8.846 8.265H3.34C1.49 8.272-.007 9.795 0 11.667v9.661c-.027 1.872 1.453 3.41 3.305 3.437h5.54l9.276 7.925a1.384 1.384 0 0 0 1.964-.185c.2-.244.312-.548.32-.864zm2.221-10.457a1.38 1.38 0 0 1-.608-1.845 7.08 7.08 0 0 0 0-5.646 1.38 1.38 0 0 1 .608-1.844 1.353 1.353 0 0 1 1.825.614 9.86 9.86 0 0 1 0 8.106 1.356 1.356 0 0 1-1.825.615m5.615 3.51a1.353 1.353 0 0 1-1.825.615 1.38 1.38 0 0 1-.608-1.845 17.16 17.16 0 0 0 0-13.896 1.38 1.38 0 0 1 .608-1.844 1.353 1.353 0 0 1 1.825.615 19.9 19.9 0 0 1 0 16.355")
	)

	val headphonesOne = WidgetIconDefinition(
		Size(33f, 34f),
		listOf("M32.454 16.77c0-9.244-7.13-16.77-15.9-16.77h-.593C7.19 0 .059 7.526.059 16.77v3.704a5 5 0 0 0-.059.682v8.098a4.675 4.675 0 0 0 4.74 4.603c2.53-.04 4.574-2.074 4.603-4.603v-8.098a4.666 4.666 0 0 0-4.662-4.672c-1.214 0-2.39.474-3.259 1.313V16.77c.01-8.493 6.529-15.397 14.529-15.397h.592c8.01 0 14.529 6.904 14.529 15.397v1.107a4.677 4.677 0 0 0-6.608-.06 4.62 4.62 0 0 0-1.392 3.339v8.098a4.675 4.675 0 0 0 4.602 4.741 4.675 4.675 0 0 0 4.74-4.602v-.534h.02V16.77zM4.672 17.857a3.305 3.305 0 0 1 3.298 3.299v8.098a3.298 3.298 0 1 1-6.597 0v-.395h.06v-8.247a3.3 3.3 0 0 1 3.248-2.755m26.38 11.397a3.298 3.298 0 1 1-6.597 0v-8.098a3.298 3.298 0 1 1 6.598 0z")
	)

	val headphonesTwo = WidgetIconDefinition(
		Size(30f, 32f),
		listOf("M24.303 3.275A14.88 14.88 0 0 0 13.456.097a14.96 14.96 0 0 0-9.967 5.376A15.33 15.33 0 0 0 .043 16.36l.232 3.095v.157l.774 10.226c.043.208.122.407.232.587q.039 0 .039.04c.206.32.55.524.928.548h3.676a4.23 4.23 0 0 0 3.01-1.262 4.34 4.34 0 0 0 1.246-3.048V22.63c0-1.144-.448-2.24-1.246-3.048a4.23 4.23 0 0 0-3.01-1.262H2.52l-.155-2.116a12.96 12.96 0 0 1 2.902-9.217 12.65 12.65 0 0 1 8.428-4.556c3.288-.35 6.581.614 9.178 2.686a12.7 12.7 0 0 1 3.774 4.912 12.9 12.9 0 0 1 1.024 6.137l-.155 2.154H24.11a4.23 4.23 0 0 0-3.01 1.263 4.34 4.34 0 0 0-1.246 3.047v4.075c.01 1.14.462 2.23 1.258 3.036a4.27 4.27 0 0 0 2.999 1.274h3.675c.255 0 .503-.084.705-.24.203-.156.349-.375.417-.622v-.079c0-.078.04-.117.04-.196l1.005-13.516A15.3 15.3 0 0 0 28.75 9.1a15.1 15.1 0 0 0-4.446-5.825z")
	)

	val play = WidgetIconDefinition(
		Size(23f, 30f),
		listOf("M21.967 13.034 3.671.454C2.111-.623 0 .547 0 2.475v25.13c0 1.96 2.111 3.099 3.671 2.024l18.296-12.581c1.377-.917 1.377-3.066 0-4.015")
	)

	val pause = WidgetIconDefinition(
		Size(23f, 29f),
		listOf(
			"M19.089 4.64915V22.6738C19.089 24.2936 17.7754 25.6072 16.1556 25.6072C14.5359 25.6072 13.2223 24.2936 13.2223 22.6738V4.64915C13.2223 3.0294 14.5359 1.71582 16.1556 1.71582C17.7754 1.71582 19.089 3.0294 19.089 4.64915Z",
			"M7.47397 4.64915V22.6738C7.47397 24.2936 6.16039 25.6072 4.54063 25.6072C2.92088 25.6072 1.6073 24.2936 1.6073 22.6738V4.64915C1.61718 3.0294 2.93076 1.71582 4.55051 1.71582C6.17026 1.71582 7.48384 3.0294 7.48384 4.64915H7.47397Z"
		)
	)

	/** Lucide "book-open-text", drawn as a 2-unit stroke in a 24x24 box. */
	val bookOpenText = WidgetIconDefinition(
		Size(24f, 24f),
		listOf(
			"M12 7v14", "M16 12h2", "M16 8h2", "M6 12h2", "M6 8h2",
			"M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z"
		)
	)

	/** The closed-state hook chevron (21x37), pointing left; mirrored for direction "reverse". */
	val chevronLeft = WidgetIconDefinition(
		Size(21f, 37f),
		listOf("M0.00333516 18.2224L0.00333516 18.2114C0.00667112 17.8595 0.158406 17.5218 0.42353 17.2757L18.6186 0.379542C19.1706 -0.133275 20.0576 -0.125385 20.5996 0.396899C21.1398 0.920761 21.1331 1.7602 20.5812 2.27144L3.38657 18.2366L20.5945 34.743C21.1365 35.2637 21.1331 36.1031 20.5812 36.6175C20.031 37.1319 19.1439 37.1272 18.6003 36.6049L0.403522 19.1534C0.145068 18.9056 -8.11769e-07 18.5711 -7.96596e-07 18.224L0.00333516 18.2224Z")
	)

	// Material icons (Apache 2.0), 24x24: the SDK draws them itself instead of depending on material-icons
	val close = WidgetIconDefinition(
		Size(24f, 24f),
		listOf("M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z")
	)

	val person = WidgetIconDefinition(
		Size(24f, 24f),
		listOf("M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z")
	)

	val star = WidgetIconDefinition(
		Size(24f, 24f),
		listOf("M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z")
	)

	/** The circle icon for the configured `behavior.icon`, or pause while playing. */
	fun circleIcon(icon: String, playing: Boolean): WidgetIconDefinition = when {
		playing -> pause
		icon == "icon-speaker" -> speaker
		icon == "icon-headphones-one" -> headphonesOne
		icon == "icon-headphones-two" -> headphonesTwo
		else -> play
	}

	fun path(definition: WidgetIconDefinition): Path {
		val path = Path()
		definition.paths.forEach { data -> path.addPath(PathParser().parsePathString(data).toPath()) }
		return path
	}
}

/** Draws an icon scaled to fit like a CSS `mask-size: contain`, filled, or stroked when [strokeWidth] is set. */
@Composable
internal fun WidgetIconView(
	definition: WidgetIconDefinition,
	color: Color,
	modifier: Modifier = Modifier,
	strokeWidth: Float? = null,
	mirrored: Boolean = false
) {
	val path = remember(definition) { WidgetIcons.path(definition) }
	Canvas(modifier = modifier) {
		drawIconPath(path, definition.viewBox, color, strokeWidth, mirrored, definition.origin)
	}
}

private fun DrawScope.drawIconPath(
	path: Path,
	viewBox: Size,
	color: Color,
	strokeWidth: Float?,
	mirrored: Boolean,
	origin: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero
) {
	val factor = minOf(size.width / viewBox.width, size.height / viewBox.height)
	val left = (size.width - viewBox.width * factor) / 2
	val top = (size.height - viewBox.height * factor) / 2
	translate(left, top) {
		scale(if (mirrored) -factor else factor, factor, pivot = androidx.compose.ui.geometry.Offset.Zero) {
			translate((if (mirrored) -viewBox.width else 0f) - origin.x, -origin.y) {
				if (strokeWidth == null) {
					drawPath(path, color)
				} else {
					drawPath(path, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
				}
			}
		}
	}
}
