package com.airwave.wifianalyzer.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ReportExporterTest {

    @Test
    fun `plain text is left untouched`() {
        assertEquals("Kamar Utama", ReportExporter.escapeCell("Kamar Utama"))
        assertEquals("", ReportExporter.escapeCell(""))
    }

    @Test
    fun `commas and quotes are escaped`() {
        assertEquals("\"Rumah, Lantai 2\"", ReportExporter.escapeCell("Rumah, Lantai 2"))
        assertEquals("\"Rumah \"\"A\"\"\"", ReportExporter.escapeCell("Rumah \"A\""))
        assertEquals("\"baris1\nbaris2\"", ReportExporter.escapeCell("baris1\nbaris2"))
    }

    @Test
    fun `spreadsheet formula prefixes are neutralised`() {
        assertEquals("'=SUM(A1:A2)", ReportExporter.escapeCell("=SUM(A1:A2)"))
        assertEquals("'+1+1", ReportExporter.escapeCell("+1+1"))
        assertEquals("'-2+3", ReportExporter.escapeCell("-2+3"))
        assertEquals("'@SUM(A1)", ReportExporter.escapeCell("@SUM(A1)"))
        assertEquals("'\tcmd", ReportExporter.escapeCell("\tcmd"))
    }

    @Test
    fun `formula guard still quotes values containing separators`() {
        assertEquals("\"'=A1,B2\"", ReportExporter.escapeCell("=A1,B2"))
    }

    @Test
    fun `leading whitespace before formula prefix is also neutralised`() {
        assertEquals("' =SUM(A1:A2)", ReportExporter.escapeCell(" =SUM(A1:A2)"))
        assertEquals("'  +cmd", ReportExporter.escapeCell("  +cmd"))
    }
}
