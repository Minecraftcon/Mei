package com.shado.localai.tools

import java.io.File

/**
 * Unified interface for reading and writing structured document/artifact formats.
 */
interface ArtifactCodec {
    val supportedExtensions: Set<String>
    fun readText(file: File): String
    fun writeFromText(file: File, content: String)
}

/**
 * Registry for [ArtifactCodec] implementations, keyed by file extension.
 */
object ArtifactCodecRegistry {
    private val codecs = mutableListOf<ArtifactCodec>(
        PdfCodec,
        DocxCodec,
        CsvCodec,
        XlsxCodec
    )

    fun register(codec: ArtifactCodec) {
        if (codec !in codecs) codecs.add(codec)
    }

    fun forExtension(ext: String): ArtifactCodec? {
        val normalized = ext.trimStart('.').lowercase()
        return codecs.firstOrNull { normalized in it.supportedExtensions }
    }

    fun all(): List<ArtifactCodec> = codecs.toList()
}
