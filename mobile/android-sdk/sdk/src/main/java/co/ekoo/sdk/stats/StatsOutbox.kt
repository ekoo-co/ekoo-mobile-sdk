package co.ekoo.sdk.stats

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import co.ekoo.sdk.EkooLogEvent
import co.ekoo.sdk.EkooLogLevel
import co.ekoo.sdk.EkooSdk
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The statistics to send, kept on disk until the server has them: each is written to its own file first, sent in
 * order, and removed only on a 2xx. No network, a timeout or a server failure keeps them all, tried again after a
 * while, when the network is back, when a widget sends another one, or by a job once the app is closed.
 *
 * One the server refuses (4xx) does not hold up the others: it is logged as an error and tried again at the app's
 * next launches, for [REFUSED_MAX_AGE_MS].
 *
 * Each carries an `eventId`, the same each time it is tried: a send whose answer was lost is sent twice.
 */
internal class StatsOutbox(
	directory: () -> File,
	/** Everything runs there, one at a time */
	private val scope: CoroutineScope,
	private val clock: () -> Long = { System.currentTimeMillis() },
	private val log: (EkooLogLevel, String) -> Unit = { _, _ -> },
	/** Called when stats start to wait, then when none is left */
	private val onPendingChanged: (Boolean) -> Unit = {},
	/** Posts a body to a server and returns the HTTP status; throws when there is no answer */
	private val post: suspend (baseUrl: String, body: String) -> Int
) {
	/** Asked on the outbox's own thread: the app's main one never waits for the disk */
	private val directory by lazy(LazyThreadSafetyMode.NONE, directory)
	private var sequence = 0
	private var isPending = false
	private var failures = 0
	/** Refused since the app started: not tried again before its next launch */
	private val refused = mutableSetOf<String>()
	/** Not written (disk full): still sent, from memory */
	private val unwritten = LinkedHashMap<String, String>()
	private var draining: Job? = null
	private var retry: Job? = null
	/** The names to send, in order: read from the disk once per drain, then kept up to date, rather than listed again
	 * for each stat sent */
	private val queued = ArrayList<String>()

	/** Kept then sent, whatever becomes of the caller: its screen closing does not cancel it. */
	fun add(baseUrl: String, body: JSONObject) {
		body.put("eventId", UUID.randomUUID().toString())
		val content = JSONObject().put("baseUrl", baseUrl).put("body", body.toString()).toString()
		val at = clock()
		scope.launch {
			// Sorted by name, they are sent in the order they happened
			val name = "%015d-%06d-%s.json".format(java.util.Locale.ROOT, at, sequence++ % 1_000_000, UUID.randomUUID())
			try {
				write(name, content)
			} catch (error: Exception) {
				unwritten[name] = content
				log(EkooLogLevel.WARNING, "A widget stat could not be kept on disk: ${error.message}")
			}
			setPending(true)
			// Sent by the drain under way
			if (draining?.isActive == true) enqueue(name)
			// Waiting after a failure: sent with the others when the wait ends
			if (retry?.isActive != true) drain()
		}
	}

	/** Sends what waits now, without waiting for the next try (the network is back, the app starts). */
	fun flush() {
		scope.launch {
			failures = 0
			drain()
		}
	}

	/** Sends what waits, then tells whether some is left to send. */
	fun flush(onDone: (Boolean) -> Unit) {
		scope.launch {
			failures = 0
			drain().join()
			onDone(waiting().isNotEmpty())
		}
	}

	private fun drain(): Job {
		retry?.cancel()
		retry = null
		draining?.takeIf { it.isActive }?.let { return it }
		return scope.launch {
			queued.clear()
			queued.addAll(waiting())
			while (true) {
				val name = queued.firstOrNull() ?: break
				setPending(true)
				if (!send(name)) {
					retryLater()
					return@launch
				}
			}
			failures = 0
			setPending(false)
		}.also { draining = it }
	}

	/** Whether the next one can be sent: false when the server cannot be reached now. */
	private suspend fun send(name: String): Boolean {
		val content = try {
			unwritten[name] ?: File(directory, name).readText()
		} catch (error: IOException) {
			refuse(name)
			log(EkooLogLevel.ERROR, "A widget stat could not be read: ${error.message}")
			return true
		}
		val (baseUrl, body) = try {
			JSONObject(content).let { it.getString("baseUrl") to it.getString("body") }
		} catch (_: org.json.JSONException) {
			// Never written whole: nothing to send
			remove(name)
			return true
		}
		val status = try {
			post(baseUrl, body)
		} catch (cancelled: CancellationException) {
			throw cancelled
		} catch (error: Exception) {
			log(EkooLogLevel.WARNING, "Widget stats wait for the network: ${error.message}")
			return false
		}
		return when (status) {
			in 200..299 -> {
				remove(name)
				true
			}
			408, 425, 429, in 300..399, in 500..599 -> {
				log(EkooLogLevel.WARNING, "Widget stats wait for the server: HTTP $status")
				false
			}
			else -> {
				log(EkooLogLevel.ERROR, "The server refused a widget stat: HTTP $status")
				val at = name.substringBefore('-').toLongOrNull() ?: 0L
				if (clock() - at > REFUSED_MAX_AGE_MS) remove(name) else refuse(name)
				true
			}
		}
	}

	private fun retryLater() {
		val wait = RETRY_DELAYS_MS[failures.coerceAtMost(RETRY_DELAYS_MS.lastIndex)]
		failures++
		retry = scope.launch {
			delay(wait)
			retry = null
			drain()
		}
	}

	private fun write(name: String, content: String) {
		if (!directory.isDirectory && !directory.mkdirs()) throw IOException("no directory")
		// Whole or not at all: renamed once written
		val part = File(directory, "$name.part")
		try {
			part.writeText(content)
			if (!part.renameTo(File(directory, name))) throw IOException("not renamed")
		} catch (error: IOException) {
			part.delete()
			throw error
		}
		val names = files()
		if (names.size > MAX_WAITING) {
			log(EkooLogLevel.ERROR, "Too many widget stats wait: the oldest are dropped")
			names.take(names.size - MAX_WAITING).forEach(::remove)
		}
	}

	private fun remove(name: String) {
		queued.remove(name)
		// Not deleted: not sent again by this run at least
		if (unwritten.remove(name) == null && !File(directory, name).delete()) refused += name
	}

	/** Not tried again before the app's next launch */
	private fun refuse(name: String) {
		refused += name
		queued.remove(name)
	}

	private fun enqueue(name: String) {
		// Usually the last: its name starts with the time it happened
		val index = queued.indexOfLast { it < name } + 1
		queued.add(index, name)
	}

	private fun files(): List<String> = directory.list { _, name -> name.endsWith(".json") }?.sorted().orEmpty()

	private fun waiting(): List<String> = (files() + unwritten.keys).filter { it !in refused }.sorted()

	private fun setPending(pending: Boolean) {
		if (pending == isPending) return
		isPending = pending
		onPendingChanged(pending)
	}

	companion object {
		val RETRY_DELAYS_MS = listOf(5_000L, 15_000L, 30_000L, 60_000L)
		const val REFUSED_MAX_AGE_MS = 30L * 24 * 3600 * 1000
		/** About 1 kB each: weeks offline, not the phone's storage */
		const val MAX_WAITING = 5_000

		@Volatile
		private var instance: StatsOutbox? = null

		/** The app's, which sends what its last run left. */
		fun get(context: Context): StatsOutbox = instance ?: synchronized(this) {
			instance ?: create(context.applicationContext ?: context).also {
				instance = it
				it.flush()
			}
		}

		private fun create(context: Context): StatsOutbox {
			val thread = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "ekoo-stats").apply { isDaemon = true } }
			val main = Handler(Looper.getMainLooper())
			val http = HttpStatsPost()
			val outbox = StatsOutbox(
				directory = { File(context.noBackupFilesDir, "ekoo-stats") },
				scope = CoroutineScope(SupervisorJob() + thread.asCoroutineDispatcher()),
				log = { level, message ->
					// The app's logger is called on the main thread
					main.post { runCatching { EkooSdk.requireConfiguration().logger?.invoke(EkooLogEvent(level, message)) } }
				},
				onPendingChanged = { pending -> StatsJobService.schedule(context, pending) },
				post = http::post
			)
			runCatching {
				context.getSystemService(ConnectivityManager::class.java)
					?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
						override fun onAvailable(network: Network) = outbox.flush()
					})
			}
			return outbox
		}
	}
}

/** Keeps the stats in the app's outbox, which sends them. */
internal class OutboxStatsService(context: Context) : EkooStatsService {
	private val outbox = StatsOutbox.get(context)

	override suspend fun sendStats(baseUrl: String, envelope: WidgetStatsEnvelope, apiKey: String?) {
		outbox.add(baseUrl, envelope.toJson())
	}
}

/**
 * Sends the stats left by an app closed before they were sent, once there is a network: the system starts it, even
 * if the app is never opened again. Cancelled when the app has sent them all itself.
 */
internal class StatsJobService : JobService() {
	override fun onStartJob(params: JobParameters): Boolean {
		StatsOutbox.get(this).flush { left -> jobFinished(params, left) }
		return true
	}

	/** Stopped by the system (network lost): tried again later. */
	override fun onStopJob(params: JobParameters): Boolean = true

	companion object {
		/** Negative: out of the ids WorkManager gives to the app's own jobs */
		private const val JOB_ID = -0x656B6F6F

		fun schedule(context: Context, pending: Boolean) {
			runCatching {
				val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
				if (!pending) {
					scheduler.cancel(JOB_ID)
					return
				}
				// Waiting or running already: scheduled again, it would stop itself
				if (scheduler.getPendingJob(JOB_ID) != null) return
				scheduler.schedule(
					JobInfo.Builder(JOB_ID, ComponentName(context, StatsJobService::class.java))
						.setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
						// The app sends them itself meanwhile
						.setMinimumLatency(30_000)
						.build()
				)
			}
		}
	}
}
