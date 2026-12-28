package com.example.data.excel

import android.util.Xml
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.DtrStatus
import com.example.data.local.MobileStatus
import com.example.data.local.TdcReason
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.ReviewStatus
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ParsedSpreadsheet(
  val fileName: String,
  val headers: List<String>,
  val rows: List<List<String>>
)

data class ColumnMapping(
  val mrNameIdx: Int = -1,
  val consumerNoIdx: Int = -1,
  val consumerNameIdx: Int = -1,
  val addressIdx: Int = -1,
  val villageIdx: Int = -1,
  val mobileNoIdx: Int = -1,
  val dtrNoIdx: Int = -1,
  val meterNoIdx: Int = -1,
  val categoryIdx: Int = -1,
  val loadIdx: Int = -1,
  val connectionStatusIdx: Int = -1
)

object ExcelWorkbookManager {

  fun parseSpreadsheet(
    inputStream: InputStream,
    fileName: String
  ): ParsedSpreadsheet {
    val lower = fileName.lowercase(Locale.ROOT)
    return if (lower.endsWith(".csv") || lower.endsWith(".tsv") || lower.endsWith(".txt")) {
      parseCsv(inputStream, fileName, if (lower.endsWith(".tsv")) '\t' else ',')
    } else {
      parseXlsx(inputStream, fileName)
    }
  }

  private fun parseCsv(
    inputStream: InputStream,
    fileName: String,
    delimiter: Char
  ): ParsedSpreadsheet {
    val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
    val allRows = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val currentField = StringBuilder()
    var inQuotes = false

    val content = reader.readText().removePrefix("\uFEFF")
    var i = 0
    while (i < content.length) {
      val c = content[i]
      if (inQuotes) {
        if (c == '"') {
          if (i + 1 < content.length && content[i + 1] == '"') {
            currentField.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          currentField.append(c)
        }
      } else {
        when (c) {
          '"' -> inQuotes = true
          delimiter -> {
            currentRow.add(currentField.toString().trim())
            currentField.clear()
          }
          '\r' -> {
            if (i + 1 < content.length && content[i + 1] == '\n') i++
            currentRow.add(currentField.toString().trim())
            currentField.clear()
            if (currentRow.any { it.isNotEmpty() }) {
              allRows.add(currentRow.toList())
            }
            currentRow.clear()
          }
          '\n' -> {
            currentRow.add(currentField.toString().trim())
            currentField.clear()
            if (currentRow.any { it.isNotEmpty() }) {
              allRows.add(currentRow.toList())
            }
            currentRow.clear()
          }
          else -> currentField.append(c)
        }
      }
      i++
    }
    if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(currentField.toString().trim())
      if (currentRow.any { it.isNotEmpty() }) {
        allRows.add(currentRow.toList())
      }
    }

    if (allRows.isEmpty()) {
      return ParsedSpreadsheet(fileName, emptyList(), emptyList())
    }
    val headers = allRows.first()
    val dataRows = allRows.drop(1).map { row ->
      if (row.size < headers.size) row + List(headers.size - row.size) { "" } else row
    }
    return ParsedSpreadsheet(fileName, headers, dataRows)
  }

  private fun parseXlsx(inputStream: InputStream, fileName: String): ParsedSpreadsheet {
    val entries = mutableMapOf<String, ByteArray>()
    ZipInputStream(inputStream).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          val buffer = ByteArrayOutputStream()
          val chunk = ByteArray(4096)
          var read: Int
          while (zis.read(chunk).also { read = it } != -1) {
            buffer.write(chunk, 0, read)
          }
          entries[entry.name] = buffer.toByteArray()
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    if (entries.isEmpty()) {
      throw IllegalArgumentException("Not a valid .xlsx workbook. If using legacy .xls, please save as .xlsx or .csv.")
    }

    val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()

    // Locate first worksheet XML
    val sheetPath = entries.keys
      .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
      .sortedWith(compareBy({ it.length }, { it }))
      .firstOrNull()
      ?: throw IllegalArgumentException("No worksheet found inside Excel file.")

    val rawRows = parseWorksheet(entries.getValue(sheetPath), sharedStrings)
    if (rawRows.isEmpty()) {
      return ParsedSpreadsheet(fileName, emptyList(), emptyList())
    }
    val maxCols = rawRows.maxOfOrNull { it.size } ?: 0
    val normalized = rawRows.map { row ->
      if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
    }
    val headers = normalized.first()
    val dataRows = normalized.drop(1).filter { row -> row.any { it.isNotBlank() } }
    return ParsedSpreadsheet(fileName, headers, dataRows)
  }

  private fun parseSharedStrings(bytes: ByteArray): List<String> {
    val result = mutableListOf<String>()
    val parser = Xml.newPullParser()
    parser.setInput(bytes.inputStream(), "UTF-8")
    var insideSi = false
    var insideT = false
    var insidePhonetic = false
    val current = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      val tag = parser.name?.substringAfter(':')
      when (event) {
        XmlPullParser.START_TAG -> {
          when (tag) {
            "si" -> {
              insideSi = true
              insidePhonetic = false
              current.clear()
            }
            "rPh" -> if (insideSi) insidePhonetic = true
            "t" -> if (insideSi && !insidePhonetic) insideT = true
          }
        }
        XmlPullParser.TEXT -> {
          if (insideSi && insideT && !insidePhonetic) current.append(parser.text)
        }
        XmlPullParser.END_TAG -> {
          when (tag) {
            "t" -> insideT = false
            "rPh" -> insidePhonetic = false
            "si" -> {
              result.add(current.toString())
              insideSi = false
            }
          }
        }
      }
      event = parser.next()
    }
    return result
  }

  private fun parseWorksheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val parser = Xml.newPullParser()
    parser.setInput(bytes.inputStream(), "UTF-8")

    var currentRowCells = mutableMapOf<Int, String>()
    var currentColIndex = -1
    var currentCellType = ""
    var inCell = false
    var inValue = false
    var inInlineStr = false
    var inT = false
    val textBuf = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "row" -> {
              currentRowCells = mutableMapOf()
            }
            "c" -> {
              inCell = true
              val ref = parser.getAttributeValue(null, "r")
              currentColIndex = if (!ref.isNullOrBlank()) colRefToIndex(ref) else (currentColIndex + 1)
              currentCellType = parser.getAttributeValue(null, "t") ?: ""
              textBuf.clear()
            }
            "v" -> if (inCell) {
              inValue = true
              textBuf.clear()
            }
            "is" -> if (inCell) {
              inInlineStr = true
              textBuf.clear()
            }
            "t" -> if (inInlineStr) inT = true
          }
        }
        XmlPullParser.TEXT -> {
          if (inValue || (inInlineStr && inT)) {
            textBuf.append(parser.text)
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "t" -> inT = false
            "is" -> {
              inInlineStr = false
              if (currentColIndex >= 0) {
                currentRowCells[currentColIndex] = textBuf.toString().trim()
              }
            }
            "v" -> {
              inValue = false
              val raw = textBuf.toString().trim()
              val resolved = when (currentCellType) {
                "s" -> {
                  val idx = raw.toIntOrNull()
                  if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                }
                "str", "e" -> raw
                "b" -> if (raw == "1") "TRUE" else "FALSE"
                else -> formatNumericCell(raw)
              }
              if (currentColIndex >= 0) {
                currentRowCells[currentColIndex] = resolved.trim()
              }
            }
            "c" -> inCell = false
            "row" -> {
              if (currentRowCells.isNotEmpty()) {
                val maxIdx = currentRowCells.keys.maxOrNull() ?: -1
                val rowList = (0..maxIdx).map { idx -> currentRowCells[idx] ?: "" }
                if (rowList.any { it.isNotBlank() }) {
                  rows.add(rowList)
                }
              }
              currentColIndex = -1
            }
          }
        }
      }
      event = parser.next()
    }
    return rows
  }

  private fun formatNumericCell(raw: String): String {
    if (raw.isBlank()) return ""
    return try {
      val bd = BigDecimal(raw)
      val stripped = bd.stripTrailingZeros()
      if (stripped.scale() <= 0) stripped.toPlainString() else bd.toPlainString()
    } catch (_: NumberFormatException) {
      raw
    }
  }

  private fun colRefToIndex(ref: String): Int {
    var col = 0
    for (ch in ref) {
      if (ch.isLetter()) {
        col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
      } else {
        break
      }
    }
    return (col - 1).coerceAtLeast(0)
  }

  fun autoDetectMapping(headers: List<String>): ColumnMapping {
    val normalized = headers.map { header ->
      header.lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
    }
    val usedIndices = mutableSetOf<Int>()

    fun findBestIdx(
      keywords: List<String>,
      excludedTokens: List<String> = emptyList()
    ): Int {
      // 1. Exact header match in keyword priority order
      for (kw in keywords) {
        val idx = normalized.indices.firstOrNull { i ->
          i !in usedIndices && normalized[i] == kw
        }
        if (idx != null) {
          usedIndices.add(idx)
          return idx
        }
      }
      // 2. Whole-word or phrase contains match in keyword priority order, respecting exclusions
      for (kw in keywords) {
        val wordRegex = Regex("(^|\\s)${Regex.escape(kw)}(\\s|$)")
        val wordIdx = normalized.indices.firstOrNull { i ->
          if (i in usedIndices) return@firstOrNull false
          val h = normalized[i]
          val excluded = excludedTokens.any { ex -> h.contains(ex) }
          !excluded && wordRegex.containsMatchIn(h)
        }
        if (wordIdx != null) {
          usedIndices.add(wordIdx)
          return wordIdx
        }
      }
      // 3. Substring fallback in keyword priority order, respecting exclusions
      for (kw in keywords) {
        val subIdx = normalized.indices.firstOrNull { i ->
          if (i in usedIndices) return@firstOrNull false
          val h = normalized[i]
          val excluded = excludedTokens.any { ex -> h.contains(ex) }
          !excluded && h.contains(kw)
        }
        if (subIdx != null) {
          usedIndices.add(subIdx)
          return subIdx
        }
      }
      return -1
    }

    // Match specific multi-word columns first before generic single-word ones
    val mrIdx = findBestIdx(
      keywords = listOf("mr name", "meter reader name", "meter reader", "mr code", "mr"),
      excludedTokens = listOf("consumer", "customer", "village", "dtr")
    )
    val consumerNoIdx = findBestIdx(
      keywords = listOf(
        "consumer no",
        "consumer number",
        "cons no",
        "ca no",
        "account no",
        "consumer id",
        "service no",
        "sc no"
      ),
      excludedTokens = listOf("master consumer", "name")
    )
    val consumerNameIdx = findBestIdx(
      keywords = listOf(
        "consumer name",
        "cons name",
        "customer name",
        "beneficiary name",
        "account name",
        "name"
      ),
      excludedTokens = listOf("mr", "reader", "village", "dtr", "division", "feeder", "sub")
    )
    val villageIdx = findBestIdx(
      keywords = listOf("village name", "village", "gram", "habitation", "hab", "locality"),
      excludedTokens = listOf("consumer")
    )
    val addressIdx = findBestIdx(
      keywords = listOf("master address", "consumer address", "address", "addr", "location")
    )
    val mobileIdx = findBestIdx(
      keywords = listOf("mobile no", "mobile number", "mob no", "mobile", "phone no", "phone", "contact")
    )
    val dtrIdx = findBestIdx(
      keywords = listOf("dtr no", "dtr number", "dtr code", "dtr", "transformer no", "transformer")
    )
    val meterIdx = findBestIdx(
      keywords = listOf("smart meter no", "meter no", "meter number", "smart meter", "meter sl no", "meter")
    )
    val categoryIdx = findBestIdx(
      keywords = listOf("category", "tariff category", "consumer category", "supply category", "con category", "tariff", "cat"),
      excludedTokens = listOf("sub")
    )
    val loadIdx = findBestIdx(
      keywords = listOf("connected load", "sanctioned load", "contract demand", "load kw", "load", "kw", "kva"),
      excludedTokens = listOf("dtr", "transformer", "upload", "download")
    )
    val connectionStatusIdx = findBestIdx(
      keywords = listOf("connection status", "conn status", "supply status", "consumer status", "meter status", "status"),
      excludedTokens = listOf("mobile", "dtr", "visit", "payment")
    )

    return ColumnMapping(
      mrNameIdx = mrIdx,
      consumerNoIdx = consumerNoIdx,
      consumerNameIdx = consumerNameIdx,
      addressIdx = addressIdx,
      villageIdx = villageIdx,
      mobileNoIdx = mobileIdx,
      dtrNoIdx = dtrIdx,
      meterNoIdx = meterIdx,
      categoryIdx = categoryIdx,
      loadIdx = loadIdx,
      connectionStatusIdx = connectionStatusIdx
    )
  }

  fun mapRowsToConsumers(
    rows: List<List<String>>,
    mapping: ColumnMapping
  ): List<ConsumerEntity> {
    val now = System.currentTimeMillis()
    return rows.mapIndexedNotNull { idx, row ->
      fun get(col: Int): String = if (col in row.indices) row[col].trim() else ""
      val consumerNo = get(mapping.consumerNoIdx).ifBlank { "AUTO-${idx + 1}" }
      val consumerName = get(mapping.consumerNameIdx)
      if (consumerNo.isBlank() && consumerName.isBlank()) return@mapIndexedNotNull null
      val village = get(mapping.villageIdx)
      ConsumerEntity(
        mrName = get(mapping.mrNameIdx).ifBlank { "Unassigned MR" },
        consumerNo = consumerNo,
        consumerName = consumerName.ifBlank { "Consumer $consumerNo" },
        masterAddress = get(mapping.addressIdx),
        masterVillage = village,
        masterMobileNo = get(mapping.mobileNoIdx),
        masterDtrNo = get(mapping.dtrNoIdx),
        masterMeterNo = get(mapping.meterNoIdx),
        masterCategory = get(mapping.categoryIdx),
        masterLoad = get(mapping.loadIdx),
        masterConnectionStatus = get(mapping.connectionStatusIdx),
        visitedVillage = village,
        importedAt = now
      )
    }
  }

  fun writeFieldReportXlsx(outputStream: OutputStream, consumers: List<ConsumerEntity>) {
    val headers = listOf(
      "MR Name",
      "Consumer No",
      "Consumer Name",
      "Category",
      "Load",
      "Master Connection Status",
      "Master Address",
      "Master Village",
      "Visited Village",
      "Master Mobile No",
      "Mobile Status",
      "Updated Mobile No",
      "Master DTR No",
      "DTR Status",
      "Updated DTR No",
      "Connection Status",
      "Billed Meter Reading (kWh)",
      "TDC Reason",
      "Smart Meter No",
      "Master Consumer No (Running From)",
      "Photo Reference",
      "Latitude",
      "Longitude",
      "GPS Accuracy (m)",
      "Visit Status",
      "Inspected At",
      "Remarks"
    )
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val rows = consumers.map { c ->
      val mobileStatusLabel = MobileStatus.fromCode(c.mobileStatus).label
      val dtrStatusLabel = DtrStatus.fromCode(c.dtrStatus).label
      val connLabel = ConnectionStatus.fromCode(c.connectionStatus).label
      val tdcLabel = if (c.connectionStatus == ConnectionStatus.TDC.code) {
        TdcReason.fromCode(c.tdcReason).label
      } else ""
      val visitedLabel = if (c.isVisited) "Completed" else "Pending"
      val inspectedStr = if (c.inspectedAt > 0L) dateFmt.format(Date(c.inspectedAt)) else ""

      listOf(
        c.mrName,
        c.consumerNo,
        c.consumerName,
        c.masterCategory,
        c.masterLoad,
        c.masterConnectionStatus,
        c.masterAddress,
        c.masterVillage,
        c.visitedVillage,
        c.masterMobileNo,
        mobileStatusLabel,
        c.correctedMobileNo,
        c.masterDtrNo,
        dtrStatusLabel,
        c.correctedDtrNo,
        connLabel,
        c.meterReading,
        tdcLabel,
        c.smartMeterNo,
        c.masterConsumerNo,
        c.meterPhotoUri,
        c.latitude,
        c.longitude,
        c.locationAccuracyMeters,
        visitedLabel,
        inspectedStr,
        c.remarks
      )
    }
    writeXlsxWorkbook(outputStream, "Field Visit Report", headers, rows)
  }

  fun writeMasterTemplateXlsx(outputStream: OutputStream) {
    val headers = listOf(
      "MR Name",
      "Consumer No",
      "Consumer Name",
      "Address",
      "Village",
      "Mobile No",
      "DTR No",
      "Meter No",
      "Category",
      "Load",
      "Connection Status"
    )
    val sampleRows = listOf(
      listOf("Rajesh Kumar", "1045001289", "Suresh Patel", "Near Panchayat Bhawan", "Rampur", "9876543210", "DTR-RMP-04", "SM882310", "DOM", "2.0 kW", "Running"),
      listOf("Rajesh Kumar", "1045001290", "Anita Devi", "Main Road Ward 3", "Rampur", "9812345678", "DTR-RMP-04", "SM882311", "DOM", "1.0 kW", "TDC"),
      listOf("Vikram Singh", "1045002104", "Mohan Lal", "Old Temple Lane", "Kalyanpur", "9922334455", "DTR-KLP-02", "SM882402", "COM", "4.0 kW", "Running")
    )
    writeXlsxWorkbook(outputStream, "Master Data List", headers, sampleRows)
  }

  fun writeFieldReportCsv(outputStream: OutputStream, consumers: List<ConsumerEntity>) {
    val headers = listOf(
      "MR Name", "Consumer No", "Consumer Name", "Category", "Load", "Master Connection Status",
      "Master Address", "Visited Village",
      "Master Mobile No", "Mobile Status", "Updated Mobile No",
      "Master DTR No", "DTR Status", "Updated DTR No",
      "Connection Status", "Meter Reading", "TDC Reason", "Smart Meter No",
      "Master Consumer No", "Photo URI", "Latitude", "Longitude", "GPS Accuracy (m)",
      "Visited", "Inspected At", "Remarks"
    )
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val sb = StringBuilder()
    sb.append(headers.joinToString(",") { csvEscape(it) }).append("\r\n")
    for (c in consumers) {
      val row = listOf(
        c.mrName,
        c.consumerNo,
        c.consumerName,
        c.masterCategory,
        c.masterLoad,
        c.masterConnectionStatus,
        c.masterAddress,
        c.visitedVillage,
        c.masterMobileNo,
        MobileStatus.fromCode(c.mobileStatus).label,
        c.correctedMobileNo,
        c.masterDtrNo,
        DtrStatus.fromCode(c.dtrStatus).label,
        c.correctedDtrNo,
        ConnectionStatus.fromCode(c.connectionStatus).label,
        c.meterReading,
        TdcReason.fromCode(c.tdcReason).label,
        c.smartMeterNo,
        c.masterConsumerNo,
        c.meterPhotoUri,
        c.latitude,
        c.longitude,
        c.locationAccuracyMeters,
        if (c.isVisited) "Completed" else "Pending",
        if (c.inspectedAt > 0L) dateFmt.format(Date(c.inspectedAt)) else "",
        c.remarks
      )
      sb.append(row.joinToString(",") { csvEscape(it) }).append("\r\n")
    }
    outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
    outputStream.flush()
  }

  fun writeCloudResponsesXlsx(outputStream: OutputStream, responses: List<CloudFieldResponse>) {
    val headers = listOf(
      "MR Name",
      "Submitted By Email",
      "Submitted By Name",
      "Consumer No",
      "Consumer Name",
      "Category",
      "Load",
      "Master Connection Status",
      "Master Address",
      "Master Village",
      "Visited Village",
      "Master Mobile No",
      "Mobile Status",
      "Updated Mobile No",
      "Master DTR No",
      "DTR Status",
      "Updated DTR No",
      "Connection Status",
      "Billed Meter Reading (kWh)",
      "TDC Reason",
      "Smart Meter No",
      "Master Consumer No (Running From)",
      "Photo Captured",
      "Latitude",
      "Longitude",
      "GPS Accuracy (m)",
      "Field Remarks",
      "Review Status",
      "Review Note",
      "Reviewed By",
      "Last Updated"
    )
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val rows = responses.map { r ->
      val mobileLabel = MobileStatus.fromCode(r.mobileStatus).label
      val dtrLabel = DtrStatus.fromCode(r.dtrStatus).label
      val connLabel = ConnectionStatus.fromCode(r.connectionStatus).label
      val tdcLabel = if (r.connectionStatus == ConnectionStatus.TDC.code) {
        TdcReason.fromCode(r.tdcReason).label
      } else ""
      val updatedStr = r.updatedAt?.toDate()?.let { dateFmt.format(it) } ?: ""

      listOf(
        r.mrName,
        r.submittedByEmail,
        r.submittedByName,
        r.consumerNo,
        r.consumerName,
        r.masterCategory,
        r.masterLoad,
        r.masterConnectionStatus,
        r.masterAddress,
        r.masterVillage,
        r.visitedVillage,
        r.masterMobileNo,
        mobileLabel,
        r.correctedMobileNo,
        r.masterDtrNo,
        dtrLabel,
        r.correctedDtrNo,
        connLabel,
        r.meterReading,
        tdcLabel,
        r.smartMeterNo,
        r.masterConsumerNo,
        if (r.hasPhoto) "Yes" else "No",
        r.latitude,
        r.longitude,
        r.locationAccuracyMeters,
        r.remarks,
        ReviewStatus.fromCode(r.reviewStatus).label,
        r.reviewNote,
        r.reviewedByEmail,
        updatedStr
      )
    }
    writeXlsxWorkbook(outputStream, "Master Cloud Responses", headers, rows)
  }

  fun writeCloudResponsesCsv(outputStream: OutputStream, responses: List<CloudFieldResponse>) {
    val headers = listOf(
      "MR Name", "Submitted By Email", "Consumer No", "Consumer Name",
      "Category", "Load", "Master Connection Status", "Master Address", "Visited Village",
      "Master Mobile No", "Mobile Status", "Updated Mobile No",
      "Master DTR No", "DTR Status", "Updated DTR No",
      "Connection Status", "Meter Reading", "TDC Reason", "Smart Meter No", "Master Consumer No",
      "Photo Captured", "Latitude", "Longitude", "GPS Accuracy (m)",
      "Remarks", "Review Status", "Review Note", "Reviewed By", "Last Updated"
    )
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val sb = StringBuilder()
    sb.append(headers.joinToString(",") { csvEscape(it) }).append("\r\n")
    for (r in responses) {
      val updatedStr = r.updatedAt?.toDate()?.let { dateFmt.format(it) } ?: ""
      val row = listOf(
        r.mrName,
        r.submittedByEmail,
        r.consumerNo,
        r.consumerName,
        r.masterCategory,
        r.masterLoad,
        r.masterConnectionStatus,
        r.masterAddress,
        r.visitedVillage,
        r.masterMobileNo,
        MobileStatus.fromCode(r.mobileStatus).label,
        r.correctedMobileNo,
        r.masterDtrNo,
        DtrStatus.fromCode(r.dtrStatus).label,
        r.correctedDtrNo,
        ConnectionStatus.fromCode(r.connectionStatus).label,
        r.meterReading,
        TdcReason.fromCode(r.tdcReason).label,
        r.smartMeterNo,
        r.masterConsumerNo,
        if (r.hasPhoto) "Yes" else "No",
        r.latitude,
        r.longitude,
        r.locationAccuracyMeters,
        r.remarks,
        ReviewStatus.fromCode(r.reviewStatus).label,
        r.reviewNote,
        r.reviewedByEmail,
        updatedStr
      )
      sb.append(row.joinToString(",") { csvEscape(it) }).append("\r\n")
    }
    outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
    outputStream.flush()
  }

  private fun csvEscape(value: String): String {
    val clean = value.replace("\n", " ").replace("\r", " ")
    return if (clean.contains(",") || clean.contains("\"")) {
      "\"${clean.replace("\"", "\"\"")}\""
    } else clean
  }

  private fun writeXlsxWorkbook(
    outputStream: OutputStream,
    sheetName: String,
    headers: List<String>,
    rows: List<List<String>>
  ) {
    ZipOutputStream(outputStream).use { zos ->
      fun putXml(path: String, xml: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(xml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }

      putXml(
        "[Content_Types].xml",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
      )

      putXml(
        "_rels/.rels",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
      )

      putXml(
        "xl/_rels/workbook.xml.rels",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
      )

      putXml(
        "xl/workbook.xml",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${xmlEscape(sheetName)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
      )

      putXml(
        "xl/styles.xml",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><color rgb="FF1E293B"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0B4F6C"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
  </cellXfs>
</styleSheet>"""
      )

      val sb = StringBuilder()
      sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
      sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
      sb.append("<cols>")
      headers.indices.forEach { idx ->
        val colNum = idx + 1
        sb.append("""<col min="$colNum" max="$colNum" width="20" customWidth="1"/>""")
      }
      sb.append("</cols><sheetData>")

      // Header row
      sb.append("""<row r="1">""")
      headers.forEachIndexed { colIdx, value ->
        val ref = "${indexToColRef(colIdx)}1"
        sb.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${xmlEscape(value)}</t></is></c>""")
      }
      sb.append("</row>")

      // Data rows
      rows.forEachIndexed { rIdx, row ->
        val excelRowNum = rIdx + 2
        sb.append("""<row r="$excelRowNum">""")
        headers.indices.forEach { colIdx ->
          val ref = "${indexToColRef(colIdx)}$excelRowNum"
          val cellVal = if (colIdx < row.size) row[colIdx] else ""
          sb.append("""<c r="$ref" t="inlineStr" s="2"><is><t>${xmlEscape(cellVal)}</t></is></c>""")
        }
        sb.append("</row>")
      }

      sb.append("</sheetData></worksheet>")
      putXml("xl/worksheets/sheet1.xml", sb.toString())
    }
  }

  private fun indexToColRef(index: Int): String {
    var n = index + 1
    val sb = StringBuilder()
    while (n > 0) {
      val rem = (n - 1) % 26
      sb.append(('A'.code + rem).toChar())
      n = (n - 1) / 26
    }
    return sb.reverse().toString()
  }

  private fun xmlEscape(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
      when (ch) {
        '&' -> sb.append("&amp;")
        '<' -> sb.append("&lt;")
        '>' -> sb.append("&gt;")
        '"' -> sb.append("&quot;")
        '\'' -> sb.append("&apos;")
        else -> {
          // Strip illegal XML 1.0 control characters
          val code = ch.code
          if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
            sb.append(ch)
          }
        }
      }
    }
    return sb.toString()
  }
}
