package org.futo.voiceinput.shared.whisper

import android.content.Context
import org.futo.voiceinput.shared.ggml.WhisperGGML
import org.futo.voiceinput.shared.types.ModelLoader
import java.util.concurrent.ConcurrentHashMap


class ModelManager(
    val context: Context
) {
    private val loadedModels: ConcurrentHashMap<Any, WhisperGGML> = ConcurrentHashMap()

    // One at a time: models are preloaded in parallel, and two loads of one model would leak one.
    @Synchronized
    fun obtainModel(model: ModelLoader): WhisperGGML {
        val key = model.key(context)
        if (!loadedModels.containsKey(key)) {
            loadedModels[key] = model.loadGGML(context)
        }

        return loadedModels[key]!!
    }

    fun cancelAll() {
        loadedModels.forEach {
            it.value.cancel()
        }
    }

    suspend fun cleanUp() {
        for (model in loadedModels.entries) {
            model.value.cancel()
            model.value.close()
        }

        loadedModels.clear()
    }
}
