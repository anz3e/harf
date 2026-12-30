package org.futo.inputmethod.latin.tinyasr

import android.content.Context
import org.futo.inputmethod.latin.utils.TinyAsrPacks
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Where the live voice models are kept. The built-in ones travel inside the app, gzipped, and are
 * unzipped on first use. The rest are downloaded in a browser, since harf has no internet
 * permission, and added from the file.
 */
object TinyAsrStore {
    private const val ASSETS = "tinyasr"
    private const val VAD_ASSET = "silero_vad.onnx.pack"

    /** Larger than any pack, so that a wrong file is given up on early. */
    private const val MAX_BYTES = 80L * 1024 * 1024

    private fun dir(context: Context) = File(context.filesDir, "tinyasr")

    private fun modelFile(context: Context, pack: TinyAsrPacks.Pack) =
        File(dir(context), "${pack.id}-${pack.sha256.take(8)}.tzf")

    private fun vadFile(context: Context) =
        File(dir(context), "silero_vad-${TinyAsrPacks.VAD_SHA256.take(8)}.onnx")

    private fun assetName(pack: TinyAsrPacks.Pack) = "${pack.id}.tzf.pack"

    private fun assets(context: Context): Set<String> =
        context.assets.list(ASSETS)?.toSet() ?: emptySet()

    fun isBuiltIn(context: Context, pack: TinyAsrPacks.Pack): Boolean =
        pack.builtIn && assetName(pack) in assets(context)

    fun isAvailable(context: Context, pack: TinyAsrPacks.Pack): Boolean =
        VAD_ASSET in assets(context) &&
                (modelFile(context, pack).exists() || isBuiltIn(context, pack))

    /** The model and voice detector files, unzipping built-in ones that are not out yet. */
    fun files(context: Context, pack: TinyAsrPacks.Pack): Pair<File, File> {
        val vad = vadFile(context)
        if (!vad.exists()) unpack(context, VAD_ASSET, vad)
        val model = modelFile(context, pack)
        if (!model.exists()) unpack(context, assetName(pack), model)
        return model to vad
    }

    private fun unpack(context: Context, asset: String, to: File) {
        dir(context).mkdirs()
        val part = File(to.path + ".part")
        context.assets.open("$ASSETS/$asset").use { input ->
            GZIPInputStream(input).use { it.copyTo(part.outputStream()) }
        }
        if (!part.renameTo(to)) throw IOException("Could not save ${to.name}")
    }

    /**
     * Adds a downloaded pack, gzipped or already unzipped. The checksum says which pack it is;
     * returns null if it is none of them.
     */
    fun add(context: Context, input: InputStream): TinyAsrPacks.Pack? {
        dir(context).mkdirs()
        val part = File(dir(context), "adding.part")
        try {
            val buffered = BufferedInputStream(input)
            buffered.mark(2)
            val gzipped = buffered.read() == 0x1f && buffered.read() == 0x8b
            buffered.reset()

            val digest = MessageDigest.getInstance("SHA-256")
            (if (gzipped) GZIPInputStream(buffered) else buffered).use { source ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = source.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) return null
                        digest.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                    }
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            val pack = TinyAsrPacks.all.firstOrNull { it.sha256 == sha } ?: return null
            return if (part.renameTo(modelFile(context, pack))) pack else null
        } finally {
            part.delete()
        }
    }

    fun remove(context: Context, pack: TinyAsrPacks.Pack) {
        modelFile(context, pack).delete()
    }
}
