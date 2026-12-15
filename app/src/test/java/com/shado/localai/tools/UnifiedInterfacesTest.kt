package com.shado.localai.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedInterfacesTest {
    @Test
    fun builtinMcpRegistry_containsWebViewAndBrowserAgent() {
        val webview = BuiltinMcpRegistry.get("webview")
        val browserAgent = BuiltinMcpRegistry.get("browser_agent")
        assertNotNull(webview)
        assertNotNull(browserAgent)
        assertEquals("webview", webview?.serverId)
        assertEquals("browser_agent", browserAgent?.serverId)
        assertTrue(BuiltinMcpRegistry.all().size >= 2)
    }

    @Test
    fun artifactCodecRegistry_resolvesSupportedExtensions() {
        assertEquals(PdfCodec, ArtifactCodecRegistry.forExtension("pdf"))
        assertEquals(DocxCodec, ArtifactCodecRegistry.forExtension(".DOCX"))
        assertEquals(CsvCodec, ArtifactCodecRegistry.forExtension("csv"))
        assertEquals(CsvCodec, ArtifactCodecRegistry.forExtension("tsv"))
        assertEquals(XlsxCodec, ArtifactCodecRegistry.forExtension("xlsx"))
        assertNull(ArtifactCodecRegistry.forExtension("unknown_ext"))
    }
}
