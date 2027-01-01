package com.ariaboost.app.component.adblock

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Serializes filter downloads and binary index compilation under a single mutex lock
 * so concurrent rebuilds can never corrupt compiled_index.bin.
 */
object FilterRebuildCoordinator {
    private val rebuildMutex = Mutex()
    private val _state = MutableStateFlow<FilterRebuildState>(FilterRebuildState.Idle)
    val state: StateFlow<FilterRebuildState> = _state.asStateFlow()

    val isRunning: Boolean get() = rebuildMutex.isLocked

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun rebuild(
        repository: AdblockRepository,
        forceDownload: Boolean = false,
        saveRawFilterLines: Boolean = false,
        useDefaultHosts: Boolean = true,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!rebuildMutex.tryLock()) {
            return@withContext false
        }
        val startMs = System.currentTimeMillis()
        try {
            val enabledSources = repository.sources.value.filter { source ->
                source.enabled && (useDefaultHosts || source.type != FilterListType.HOSTS || !source.isDefault)
            }
            val totalSteps = (enabledSources.size + 2).coerceAtLeast(2)

            // Step 1: Download missing / forced filter lists
            enabledSources.forEachIndexed { i, src ->
                _state.value = FilterRebuildState.Running(
                    progress = (i.toFloat() / totalSteps) * 0.6f,
                    message = "Fetching ${src.name}…",
                )
                val targetFile = repository.listFile(src.id)
                if (forceDownload || !targetFile.exists() || targetFile.length() == 0L) {
                    val result = downloadList(src.url, targetFile)
                    if (result.isSuccess) {
                        val lineCount = countNonCommentLines(targetFile)
                        repository.updateSourceMetadata(src.id, lineCount, System.currentTimeMillis(), null)
                    } else {
                        repository.updateSourceMetadata(
                            src.id,
                            src.ruleCount,
                            src.lastUpdatedMs,
                            result.exceptionOrNull()?.message ?: "Download failed",
                        )
                    }
                }
            }

            // Step 2: Compile lists + manual rules
            _state.value = FilterRebuildState.Running(0.7f, "Compiling filter index…")
            val inputs = mutableListOf<FilterInputSource>()

            enabledSources.forEach { src ->
                val f = repository.listFile(src.id)
                if (f.exists() && f.length() > 0L) {
                    inputs += FilterInputSource(
                        name = src.name,
                        type = src.type,
                        lines = f.bufferedReader().lineSequence(),
                    )
                }
            }

            val manualNormal = repository.manualFilters.value.filter { it.enabled && !it.highPriority }
            if (manualNormal.isNotEmpty()) {
                inputs += FilterInputSource(
                    name = "Manual Filters",
                    type = FilterListType.MANUAL,
                    lines = manualNormal.asSequence().map { it.rule },
                )
            }

            val manualHigh = repository.manualFilters.value.filter { it.enabled && it.highPriority }
            if (manualHigh.isNotEmpty()) {
                inputs += FilterInputSource(
                    name = "Manual Filters (High Priority)",
                    type = FilterListType.MANUAL_HIGH_PRIORITY,
                    lines = manualHigh.asSequence().map { it.rule },
                )
            }

            val compiled = FilterCompiler.compile(
                sources = inputs,
                badFilters = repository.getBadFilterRuleSet(),
                saveRawFilterLines = saveRawFilterLines,
            )

            // Step 3: Save binary index atomically via temp file
            _state.value = FilterRebuildState.Running(0.9f, "Saving compiled index…")
            val tempFile = File(repository.adblockDir, "compiled_index.bin.tmp")
            compiled.saveBinary(tempFile)
            tempFile.renameTo(repository.compiledIndexFile)

            repository.applyCompiledIndex(compiled)
            val elapsed = System.currentTimeMillis() - startMs
            _state.value = FilterRebuildState.Completed(
                ruleCount = compiled.totalNetworkRules,
                hostsCount = compiled.hostsCount,
                durationMs = elapsed,
            )
            true
        } catch (t: Throwable) {
            _state.value = FilterRebuildState.Failed(t.message ?: "Filter rebuild failed")
            false
        } finally {
            rebuildMutex.unlock()
        }
    }

    private fun downloadList(url: String, destination: File): Result<Unit> = runCatching {
        destination.parentFile?.mkdirs()
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "AriaBoost/1.0")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("HTTP ${resp.code}")
            }
            val tmp = File(destination.parentFile, "${destination.name}.tmp")
            resp.body.byteStream().use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            tmp.renameTo(destination)
        }
    }

    private fun countNonCommentLines(file: File): Int {
        var count = 0
        file.bufferedReader().useLines { lines ->
            lines.forEach { raw ->
                val t = raw.trim()
                if (t.isNotEmpty() && !t.startsWith("!") && !t.startsWith("#")) count++
            }
        }
        return count
    }
}

class FilterRebuildWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val forceDownload = inputData.getBoolean(KEY_FORCE_DOWNLOAD, false)
        val saveRawLines = inputData.getBoolean(KEY_SAVE_RAW_LINES, false)
        val useDefaultHosts = inputData.getBoolean(KEY_USE_DEFAULT_HOSTS, true)
        val repo = AdblockRepository(applicationContext)
        val ok = FilterRebuildCoordinator.rebuild(
            repository = repo,
            forceDownload = forceDownload,
            saveRawFilterLines = saveRawLines,
            useDefaultHosts = useDefaultHosts,
        )
        return if (ok) Result.success() else Result.retry()
    }

    companion object {
        const val KEY_FORCE_DOWNLOAD = "force_download"
        const val KEY_SAVE_RAW_LINES = "save_raw_lines"
        const val KEY_USE_DEFAULT_HOSTS = "use_default_hosts"
        const val UNIQUE_WORK_NAME = "ariaboost_adblock_rebuild"
    }
}
