package co.ekoo.sdk

import co.ekoo.sdk.stats.StatsOutbox
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StatsOutboxTest {
	@get:Rule
	val folder = TemporaryFolder()

	private val received = mutableListOf<Pair<String, JSONObject>>()
	private val types get() = received.map { it.second.getString("type") }
	private val logs = mutableListOf<EkooLogLevel>()
	private val pending = mutableListOf<Boolean>()
	private var calls = 0
	private var now = 1_000L

	/** A server: what it answers to each call, received on a 2xx. */
	private var answer: (type: String) -> Int = { 204 }

	private fun directory() = File(folder.root, "stats")

	/** An app's run: cancelled, it is killed. */
	private fun TestScope.run(): Pair<StatsOutbox, CoroutineScope> {
		val scope = CoroutineScope(backgroundScope.coroutineContext + Job())
		return StatsOutbox(
			directory = ::directory,
			scope = scope,
			clock = { now++ },
			log = { level, _ -> logs += level },
			onPendingChanged = { pending += it },
			post = { baseUrl, body ->
				calls++
				val json = JSONObject(body)
				answer(json.getString("type")).also { if (it in 200..299) received += baseUrl to json }
			}
		) to scope
	}

	private fun StatsOutbox.add(type: String) = add("https://app.ekoo.co", JSONObject().put("type", type))

	private fun files() = directory().list().orEmpty().toList()

	@Test
	fun `stats are sent in order, and leave the disk once received`() = runTest {
		val (outbox) = run()
		listOf("printed", "seen", "played-0").forEach { outbox.add(it) }
		runCurrent()
		assertEquals(listOf("printed", "seen", "played-0"), types)
		assertEquals("https://app.ekoo.co", received.first().first)
		assertEquals(emptyList(), files())
		assertEquals(listOf(true, false), pending)
	}

	@Test
	fun `offline, they are kept and sent in order once the network is back, with the same id`() = runTest {
		val ids = mutableListOf<String>()
		answer = { throw IOException("offline") }
		val (outbox) = run()
		outbox.add("printed")
		outbox.add("seen")
		runCurrent()
		assertEquals(2, files().size)
		ids += files().sorted().map { JSONObject(JSONObject(File(directory(), it).readText()).getString("body")).getString("eventId") }
		advanceTimeBy(60_000)
		assertEquals(2, files().size)
		answer = { 204 }
		outbox.flush()
		runCurrent()
		assertEquals(listOf("printed", "seen"), types)
		assertEquals(ids, received.map { it.second.getString("eventId") })
		assertEquals(emptyList(), files())
	}

	@Test
	fun `a server failing for hours is tried again by itself until it answers`() = runTest {
		answer = { 503 }
		val (outbox) = run()
		outbox.add("exit")
		advanceTimeBy(3 * 3600 * 1000L)
		assertTrue(calls > 150)
		answer = { 204 }
		advanceTimeBy(61_000)
		assertEquals(listOf("exit"), types)
	}

	@Test
	fun `an app killed before the send sends at its next launch`() = runTest {
		answer = { throw IOException("offline") }
		val (first, process) = run()
		first.add("played-100")
		first.add("exit")
		runCurrent()
		process.cancel()
		answer = { 204 }
		val (second) = run()
		second.flush()
		runCurrent()
		assertEquals(listOf("played-100", "exit"), types)
		assertEquals(emptyList(), files())
	}

	@Test
	fun `a refused stat is logged, does not hold up the others, and is tried again at the next launch`() = runTest {
		answer = { if (it == "printed") 400 else 204 }
		val (first, process) = run()
		first.add("printed")
		first.add("seen")
		runCurrent()
		assertEquals(listOf("seen"), types)
		assertEquals(listOf(EkooLogLevel.ERROR), logs)
		assertEquals(1, files().size)
		first.flush()
		runCurrent()
		assertEquals(2, calls)
		process.cancel()

		answer = { 204 }
		val (second) = run()
		second.flush()
		runCurrent()
		assertEquals(listOf("seen", "printed"), types)

		// Refused for too long: given up
		answer = { 400 }
		second.add("printed")
		runCurrent()
		now += StatsOutbox.REFUSED_MAX_AGE_MS + 1
		val (third) = run()
		third.flush()
		runCurrent()
		assertEquals(emptyList(), files())
	}

	@Test
	fun `a disk that cannot be written does not stop the send`() = runTest {
		directory().writeText("a file where the directory should be")
		val (outbox) = run()
		outbox.add("printed")
		outbox.add("seen")
		runCurrent()
		assertEquals(listOf("printed", "seen"), types)
	}

	@Test
	fun `a stat half written or unreadable is passed over`() = runTest {
		directory().mkdirs()
		File(directory(), "000000000000001-000000-x.json").writeText("{\"baseUrl\":")
		val (outbox) = run()
		outbox.add("seen")
		runCurrent()
		assertEquals(listOf("seen"), types)
		assertEquals(emptyList(), files())
	}

	@Test
	fun `the background job learns whether some are left`() = runTest {
		answer = { throw IOException("offline") }
		val (outbox) = run()
		outbox.add("exit")
		val left = mutableListOf<Boolean>()
		outbox.flush { left += it }
		runCurrent()
		answer = { 204 }
		outbox.flush { left += it }
		runCurrent()
		assertEquals(listOf(true, false), left)
	}

	@Test
	fun `a closed screen does not cancel its stats`() = runTest {
		val (outbox) = run()
		val screen = launch { outbox.add("exit") }
		runCurrent()
		screen.cancel()
		runCurrent()
		assertEquals(listOf("exit"), types)
	}
}
