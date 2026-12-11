package com.shado.localai.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Builds a deliberately complicated DOCX (headings, rich runs, hyperlink,
 *  ordered+bulleted lists, table with grid span, image, page break, tab,
 *  footnote, header/footer) as raw zip/XML — the same shapes real Word
 *  documents produce. */
private fun complicatedDocxBytes(): ByteArray {
    val entries = linkedMapOf<String, ByteArray>()
    fun put(name: String, xml: String) { entries[name] = xml.toByteArray(Charsets.UTF_8) }
    put("[Content_Types].xml", """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""")
    put("_rels/.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""")
    put("word/_rels/document.xml.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rId6" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/><Relationship Id="rId7" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/><Relationship Id="rId8" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/><Relationship Id="rId9" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="https://example.com/spec" TargetMode="External"/><Relationship Id="rId10" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/image1.png"/></Relationships>""")
    put("word/styles.xml", """<?xml version="1.0"?><w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:style w:type="paragraph" w:styleId="Normal"><w:name w:val="Normal"/></w:style><w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:pPr><w:outlineLvl w:val="0"/></w:pPr></w:style><w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:pPr><w:outlineLvl w:val="2"/></w:pPr></w:style><w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/></w:style></w:styles>""")
    put("word/numbering.xml", """<?xml version="1.0"?><w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:abstractNum w:abstractNumId="0"><w:lvl w:ilvl="0"><w:numFmt w:val="bullet"/><w:lvlText w:val="•"/></w:lvl><w:lvl w:ilvl="1"><w:numFmt w:val="bullet"/><w:lvlText w:val="–"/></w:lvl></w:abstractNum><w:abstractNum w:abstractNumId="1"><w:lvl w:ilvl="0"><w:numFmt w:val="decimal"/><w:lvlText w:val="%1."/></w:lvl><w:lvl w:ilvl="1"><w:numFmt w:val="lowerLetter"/><w:lvlText w:val="%2)"/></w:lvl></w:abstractNum><w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num><w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num></w:numbering>""")
    put("word/header1.xml", """<?xml version="1.0"?><w:hdr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:p><w:r><w:t>Quarterly Report — Confidential</w:t></w:r></w:p></w:hdr>""")
    put("word/footer1.xml", """<?xml version="1.0"?><w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:t>Page footer text</w:t></w:r></w:p></w:ftr>""")
    put("word/footnotes.xml", """<?xml version="1.0"?><w:footnotes xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:footnote w:type="separator" w:id="0"><w:p/></w:footnote><w:footnote w:id="1"><w:p><w:r><w:t>Source: internal survey, n = 412.</w:t></w:r></w:p></w:footnote></w:footnotes>""")
    put("docProps/core.xml", """<?xml version="1.0"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Complicated Quarterly Report</dc:title></cp:coreProperties>""")
    // 1x1 transparent PNG
    val png = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII="
    )
    entries["word/media/image1.png"] = png

    val body = """
<w:body>
  <w:p><w:pPr><w:pStyle w:val="Title"/></w:pPr><w:r><w:t xml:space="preserve">Complicated Quarterly Report</w:t></w:r></w:p>
  <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Executive Summary</w:t></w:r></w:p>
  <w:p>
    <w:r><w:t xml:space="preserve">Revenue grew </w:t></w:r>
    <w:r><w:rPr><w:b/></w:rPr><w:t>18%</w:t></w:r>
    <w:r><w:t xml:space="preserve"> year over year, </w:t></w:r>
    <w:r><w:rPr><w:i/></w:rPr><w:t>driven by enterprise deals</w:t></w:r>
    <w:r><w:t xml:space="preserve">.</w:t></w:r>
    <w:r><w:rPr><w:vertAlign w:val="superscript"/></w:rPr><w:t>1</w:t></w:r>
  </w:p>
  <w:p>
    <w:r><w:rPr><w:b/><w:i/></w:rPr><w:t xml:space="preserve">Bold-italic </w:t></w:r>
    <w:r><w:rPr><w:u w:val="single"/></w:rPr><w:t xml:space="preserve">underlined </w:t></w:r>
    <w:r><w:rPr><w:strike/></w:rPr><w:t xml:space="preserve">struck </w:t></w:r>
    <w:r><w:rPr><w:vertAlign w:val="subscript"/></w:rPr><w:t>H2O</w:t></w:r>
    <w:r><w:tab/><w:t>after-tab</w:t></w:r>
    <w:r><w:t>line</w:t><w:br/><w:t>break</w:t></w:r>
  </w:p>
  <w:p><w:r><w:t xml:space="preserve">See the </w:t></w:r><w:hyperlink r:id="rId9"><w:r><w:rPr><w:u/></w:rPr><w:t>full specification</w:t></w:r></w:hyperlink><w:r><w:t>.</w:t></w:r><w:r><w:footnoteReference w:id="1"/></w:r></w:p>
  <w:p><w:pPr><w:pStyle w:val="Heading3"/></w:pPr><w:r><w:t>Findings</w:t></w:r></w:p>
  <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="2"/></w:numPr></w:pPr><w:r><w:t>First ordered item</w:t></w:r></w:p>
  <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="2"/></w:numPr></w:pPr><w:r><w:t>Second ordered item</w:t></w:r></w:p>
  <w:p><w:pPr><w:numPr><w:ilvl w:val="1"/><w:numId w:val="2"/></w:numPr></w:pPr><w:r><w:t>Nested ordered item</w:t></w:r></w:p>
  <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="2"/></w:numPr></w:pPr><w:r><w:t>Third ordered item</w:t></w:r></w:p>
  <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>A bullet point</w:t></w:r></w:p>
  <w:p><w:pPr><w:numPr><w:ilvl w:val="1"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>Nested bullet</w:t></w:r></w:p>
  <w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:t>Centered caption</w:t></w:r></w:p>
  <w:p><w:r><w:drawing><wp:inline xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"><wp:docPr id="1" name="chart" descr="Revenue chart"/><a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:graphicData><pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:blipFill><a:blip r:embed="rId10" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/></pic:blipFill></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>
  <w:tbl>
    <w:tblPr><w:tblStyle w:val="TableGrid"/></w:tblPr>
    <w:tr><w:trPr><w:tblHeader w:val="true"/></w:trPr>
      <w:tc><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>Metric</w:t></w:r></w:p></w:tc>
      <w:tc><w:tcPr><w:gridSpan w:val="2"/></w:tcPr><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>Quarterly values</w:t></w:r></w:p></w:tc>
    </w:tr>
    <w:tr>
      <w:tc><w:p><w:r><w:t>Active users</w:t></w:r></w:p></w:tc>
      <w:tc><w:p><w:r><w:t>12,400</w:t></w:r></w:p></w:tc>
      <w:tc><w:p><w:r><w:t>15,900</w:t></w:r></w:p></w:tc>
    </w:tr>
    <w:tr>
      <w:tc><w:p><w:r><w:t>Churn</w:t></w:r></w:p></w:tc>
      <w:tc><w:p><w:r><w:t>2.1%</w:t></w:r></w:p><w:p><w:r><w:t>(improving)</w:t></w:r></w:p></w:tc>
      <w:tc><w:p><w:r><w:t>1.8%</w:t></w:r></w:p></w:tc>
    </w:tr>
  </w:tbl>
  <w:p><w:r><w:br w:type="page"/></w:r></w:p>
  <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Appendix</w:t></w:r></w:p>
  <w:p><w:r><w:t>After the page break.</w:t></w:r></w:p>
  <w:sectPr><w:headerReference w:type="default" r:id="rId7"/><w:footerReference w:type="default" r:id="rId8"/></w:sectPr>
</w:body>""".trim()
    put("word/document.xml", """<?xml version="1.0" encoding="UTF-8"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">$body</w:document>""")

    val bos = ByteArrayOutputStream()
    ZipOutputStream(bos).use { zos ->
        for ((name, bytes) in entries) { zos.putNextEntry(ZipEntry(name)); zos.write(bytes); zos.closeEntry() }
    }
    return bos.toByteArray()
}

private fun complicatedXlsxBytes(): ByteArray {
    val entries = linkedMapOf<String, ByteArray>()
    fun put(name: String, xml: String) { entries[name] = xml.toByteArray(Charsets.UTF_8) }
    put("[Content_Types].xml", """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/></Types>""")
    put("_rels/.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
    // Sheets deliberately out of file order: rels map rId->part, workbook drives order.
    put("xl/workbook.xml", """<?xml version="1.0"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Q1 Data" sheetId="7" r:id="rId3"/><sheet name="Summary" sheetId="9" r:id="rId1"/><sheet name="Hidden Notes" sheetId="11" state="veryHidden" r:id="rId2"/></sheets></workbook>""")
    put("xl/_rels/workbook.xml.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""")
    // Shared strings: [0] rich text, [1] plain, [2] with phonetic guide that must be ignored.
    put("xl/sharedStrings.xml", """<?xml version="1.0"?><sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="3" uniqueCount="3"><si><r><t>North </t></r><r><rPr><b/></rPr><t>America</t></r><r><t> region</t></r></si><si><t>Quarterly</t></si><si><t>Tokyo</t></si></sst>""")
    // Styles: xf0 general, xf1 builtin date (14), xf2 percent (10), xf3 custom currency, xf4 grouped.
    put("xl/styles.xml", """<?xml version="1.0"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="1"><numFmt numFmtId="164" formatCode="&quot;$&quot;#,##0.00"/></numFmts><cellXfs count="5"><xf numFmtId="0"/><xf numFmtId="14"/><xf numFmtId="10"/><xf numFmtId="164"/><xf numFmtId="3"/></cellXfs></styleSheet>""")
    // Sheet1 = "Q1 Data": merged header, rich shared string, date serial 45306 = 2024-01-26, percent, currency, grouped, bool, error, formula cached, formula uncached, inlineStr, sparse cell at F5, str formula result.
    put("xl/worksheets/sheet1.xml", """<?xml version="1.0"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><dimension ref="A1:F6"/><cols><col min="1" max="1" width="22" customWidth="1"/></cols><sheetData>
<row r="1"><c r="A1" t="s"><v>1</v></c><c r="B1" t="s"><v>0</v></c></row>
<row r="2"><c r="A2" t="s"><v>2</v></c><c r="B2" s="1"><v>45306</v></c><c r="C2" s="2"><v>0.425</v></c><c r="D2" s="3"><v>1234.5</v></c><c r="E2" s="4"><v>987654</v></c></row>
<row r="3"><c r="A3" t="b"><v>1</v></c><c r="B3" t="e"><v>#DIV/0!</v></c><c r="C3"><f>SUM(D2:D2)</f><v>1234.5</v></c><c r="D3" t="str"><f>TEXT(A2,"0")</f><v>calc-result</v></c></row>
<row r="4"><c r="A4" t="inlineStr"><is><t>inline text</t></is></c><c r="B4"><f>NOW()+1</f></c><c r="C4"><v>42.500</v></c></row>
<row r="6"><c r="F6" t="s"><v>1</v></c></row>
</sheetData><mergeCells count="1"><mergeCell ref="A1:B1"/></mergeCells></worksheet>""")
    put("xl/worksheets/sheet2.xml", """<?xml version="1.0"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>Total</t></is></c><c r="B1"><f>SUM('Q1 Data'!D2)</f><v>1234.5</v></c></row></sheetData></worksheet>""")
    put("xl/worksheets/sheet3.xml", """<?xml version="1.0"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>secret</t></is></c></row></sheetData></worksheet>""")
    val bos = ByteArrayOutputStream()
    ZipOutputStream(bos).use { zos ->
        for ((name, bytes) in entries) { zos.putNextEntry(ZipEntry(name)); zos.write(bytes); zos.closeEntry() }
    }
    return bos.toByteArray()
}

class DocumentCodecsTest {

    @Test
    fun docx_parsesComplicatedDocument() {
        val dir = createTempDir(); val f = File(dir, "complicated.docx")
        f.writeBytes(complicatedDocxBytes())
        val doc = com.shado.localai.tools.DocxCodec.readDocument(f)

        assertEquals("Complicated Quarterly Report", doc.title)
        assertEquals(listOf("Quarterly Report — Confidential"), doc.headers)
        assertEquals(listOf("Page footer text"), doc.footers)
        assertEquals("Source: internal survey, n = 412.", doc.footnotes["1"])
        assertTrue(doc.media.containsKey("word/media/image1.png"))

        val paras = doc.blocks.filterIsInstance<com.shado.localai.tools.DocxBlock.ParagraphBlock>().map { it.paragraph }
        val title = paras.first()
        assertEquals(1, title.headingLevel())

        val summary = paras.first { it.plainText.contains("Revenue grew") }
        assertTrue(summary.runs.any { it.bold && it.text == "18%" })
        assertTrue(summary.runs.any { it.italic && it.text.contains("driven by") })
        assertTrue(summary.runs.any { it.superscript && it.text == "1" })

        val rich = paras.first { it.plainText.contains("Bold-italic") }
        assertTrue(rich.runs.any { it.bold && it.italic })
        assertTrue(rich.runs.any { it.underline && it.text.contains("underlined") })
        assertTrue(rich.runs.any { it.strike && it.text.contains("struck") })
        assertTrue(rich.runs.any { it.subscript && it.text == "H2O" })
        assertTrue(rich.plainText.contains("after-tab"))
        assertTrue(rich.plainText.contains("linebreak"))

        val linkPara = paras.first { it.runs.any { r -> r.linkUrl != null } }
        assertEquals("https://example.com/spec", linkPara.runs.first { it.linkUrl != null }.linkUrl)

        val ordered = paras.filter { it.listOrdered }
        assertEquals(listOf(1, 2, 1, 3), ordered.map { it.listNumber })
        assertEquals(listOf(0, 0, 1, 0), ordered.map { it.listLevel })
        val bullets = paras.filter { it.listLevel >= 0 && !it.listOrdered }
        assertEquals(2, bullets.size)
        assertEquals(1, bullets[1].listLevel)

        val centered = paras.first { it.plainText.contains("Centered caption") }
        assertEquals("center", centered.align)

        val imagePara = paras.first { it.runs.any { r -> r.imageTarget != null } }
        assertEquals("word/media/image1.png", imagePara.runs.first { it.imageTarget != null }.imageTarget)

        val tables = doc.blocks.filterIsInstance<com.shado.localai.tools.DocxBlock.TableBlock>()
        assertEquals(1, tables.size)
        val table = tables[0].table
        assertEquals(3, table.size)
        assertTrue(table[0].isHeader)
        assertEquals("Metric", table[0].cells[0].plainText)
        assertEquals(2, table[0].cells[1].gridSpan) // spanned header cell
        assertEquals("Quarterly values", table[0].cells[1].plainText)
        assertEquals("15,900", table[1].cells[2].plainText)
        assertEquals("2.1%\n(improving)", table[2].cells[1].plainText)

        assertTrue(paras.any { p -> p.runs.any { it.breakType == "page" } })
        val appendix = paras.last { it.headingLevel() == 1 }
        assertEquals("Appendix", appendix.plainText)
    }

    @Test
    fun docx_markdownRoundTripPreservesContentAndMedia() {
        val dir = createTempDir(); val src = File(dir, "complicated.docx")
        src.writeBytes(complicatedDocxBytes())
        val doc = com.shado.localai.tools.DocxCodec.readDocument(src)
        val md = com.shado.localai.tools.DocxCodec.toMarkdown(doc)

        assertTrue(md.contains("# Complicated Quarterly Report"))
        assertTrue(md.contains("# Executive Summary"))
        assertTrue(md.contains("### Findings"))
        assertTrue(md.contains("**18%**"))
        assertTrue(md.contains("[full specification](https://example.com/spec)"))
        assertTrue(md.contains("1. First ordered item"))
        assertTrue(md.contains("2. Second ordered item"))
        assertTrue(md.contains("3. Third ordered item"))
        assertTrue(md.contains("- A bullet point"))
        assertTrue("Markdown was:\n$md", md.contains("| **Metric** | **Quarterly values** |  |"))
        assertTrue(md.contains("![Revenue chart](word/media/image1.png)"))
        assertTrue(md.contains("[page-break]"))
        assertTrue(md.contains("[^1]: Source: internal survey"))

        val edited = com.shado.localai.tools.DocxCodec.docFromMarkdown(md, doc)
        val out = File(dir, "roundtrip.docx")
        com.shado.localai.tools.DocxCodec.writeDocument(out, edited)

        val rereadEntries = com.shado.localai.tools.zipEntriesOf(out)
        assertTrue(rereadEntries.containsKey("word/media/image1.png"))
        assertTrue(rereadEntries.containsKey("word/styles.xml"))
        assertTrue(rereadEntries.containsKey("word/numbering.xml"))

        val reread = com.shado.localai.tools.DocxCodec.readDocument(out)
        val rp = reread.blocks.filterIsInstance<com.shado.localai.tools.DocxBlock.ParagraphBlock>().map { it.paragraph }
        assertTrue(rp.any { it.plainText.contains("Revenue grew") && it.runs.any { r -> r.bold && r.text == "18%" } })
        assertTrue(rp.any { it.runs.any { r -> r.linkUrl == "https://example.com/spec" } })
        assertTrue(rp.any { it.runs.any { r -> r.imageTarget == "word/media/image1.png" } })
        val rt = reread.blocks.filterIsInstance<com.shado.localai.tools.DocxBlock.TableBlock>().single().table
        assertEquals("Metric", rt[0].cells[0].plainText)
        assertEquals("15,900", rt[1].cells[2].plainText)
        val rOrdered = rp.filter { it.listOrdered }
        assertEquals(listOf(1, 2, 1, 3), rOrdered.map { it.listNumber })
    }

    @Test
    fun docx_writeFromScratchIsReadable() {
        val dir = createTempDir(); val f = File(dir, "new.docx")
        val doc = com.shado.localai.tools.DocxCodec.docFromMarkdown(
            "# Title\n\nSome **bold** and *italic* text with a [link](https://example.org).\n\n- one\n- two\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n"
        )
        com.shado.localai.tools.DocxCodec.writeDocument(f, doc)
        val back = com.shado.localai.tools.DocxCodec.readDocument(f)
        val paras = back.blocks.filterIsInstance<com.shado.localai.tools.DocxBlock.ParagraphBlock>().map { it.paragraph }
        assertEquals(1, paras.first().headingLevel())
        assertTrue(paras.any { it.runs.any { r -> r.bold && r.text == "bold" } })
        assertTrue(paras.any { it.runs.any { r -> r.linkUrl == "https://example.org" } })
        val table = back.blocks.filterIsInstance<com.shado.localai.tools.DocxBlock.TableBlock>().single().table
        assertEquals("B", table[0].cells[1].plainText)
        assertEquals("2", table[1].cells[1].plainText)
    }

    @Test
    fun xlsx_parsesComplicatedWorkbook() {
        val dir = createTempDir(); val f = File(dir, "complicated.xlsx")
        f.writeBytes(complicatedXlsxBytes())
        val sheets = com.shado.localai.tools.XlsxCodec.readWorkbook(f)

        // Workbook order (veryHidden sheet excluded), not file order.
        assertEquals(listOf("Q1 Data", "Summary"), sheets.map { it.name })

        val q1 = sheets[0]
        assertEquals("Quarterly", q1.grid[0][0])
        assertEquals("North America region", q1.grid[0][1]) // rich-text shared string concatenated
        assertEquals("Tokyo", q1.grid[1][0])
        assertEquals("01-15-24", q1.grid[1][1]) // builtin date format 14 on serial 45306
        assertEquals("42.50%", q1.grid[1][2])   // percent format 0.00%
        assertEquals("1,234.50", q1.grid[1][3]) // custom currency, grouped
        assertEquals("987,654", q1.grid[1][4])  // grouped integer
        assertEquals("TRUE", q1.grid[2][0])
        assertEquals("#DIV/0!", q1.grid[2][1])
        assertEquals("1234.5", q1.grid[2][2])   // cached formula value
        assertEquals("calc-result", q1.grid[2][3]) // t="str" formula result
        assertEquals("inline text", q1.grid[3][0])
        assertEquals("=NOW()+1", q1.grid[3][1]) // uncached formula shown as formula
        assertEquals("42.5", q1.grid[3][2])     // trailing zeros trimmed
        assertEquals("Quarterly", q1.grid[5][5]) // sparse F6
        assertEquals(listOf("A1:B1"), q1.mergedRanges)
        assertEquals(22f, q1.colWidths[0] ?: -1f, 0.01f)

        val summary = sheets[1]
        assertEquals("Total", summary.grid[0][0])
        assertEquals("1234.5", summary.grid[0][1])
    }

    @Test
    fun xlsx_writeWorkbookRoundTrip() {
        val dir = createTempDir(); val f = File(dir, "wb.xlsx")
        val sheets = listOf(
            com.shado.localai.tools.XlsxSheetData(
                "First Sheet", listOf(listOf("Name", "Count"), listOf("007", "42"), listOf("TRUE", "3.50")),
                mergedRanges = listOf("A1:B1")
            ),
            com.shado.localai.tools.XlsxSheetData("Second", listOf(listOf("only")))
        )
        com.shado.localai.tools.XlsxCodec.writeWorkbook(f, sheets)
        val back = com.shado.localai.tools.XlsxCodec.readWorkbook(f)
        assertEquals(listOf("First Sheet", "Second"), back.map { it.name })
        assertEquals("007", back[0].grid[1][0]) // leading zeros preserved as text
        assertEquals("42", back[0].grid[1][1])
        assertEquals("TRUE", back[0].grid[2][0])
        assertEquals("3.5", back[0].grid[2][1])
        assertEquals(listOf("A1:B1"), back[0].mergedRanges)
        assertEquals("only", back[1].grid[0][0])
    }

    @Test
    fun csv_parsesQuotedMultilineAndSemicolons() {
        val dir = createTempDir()
        val f = File(dir, "data.csv")
        f.writeText("name,note,count\n\"Doe, Jane\",\"line one\nline two \"\"quoted\"\"\",3\nplain,,0\n")
        val grid = com.shado.localai.tools.CsvCodec.readGrid(f)
        assertEquals("Doe, Jane", grid[1][0])
        assertEquals("line one\nline two \"quoted\"", grid[1][1])
        assertEquals("3", grid[1][2])
        assertEquals("", grid[2][1])

        val semi = File(dir, "semi.csv")
        semi.writeText("a;b;c\n1;2;3\n")
        val sg = com.shado.localai.tools.CsvCodec.readGrid(semi)
        assertEquals(listOf("1", "2", "3"), sg[1])

        // Round-trip through the writer.
        val out = File(dir, "out.csv")
        com.shado.localai.tools.CsvCodec.writeGrid(out, grid)
        assertEquals(grid, com.shado.localai.tools.CsvCodec.readGrid(out))
    }

    private fun createTempDir(): File {
        val d = File.createTempFile("codec-test", "").apply { delete(); mkdirs() }
        d.deleteOnExit()
        return d
    }
}
