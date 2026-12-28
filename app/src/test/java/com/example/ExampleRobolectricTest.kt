package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.excel.ExcelWorkbookManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Field Visit Workflow", appName)
  }

  @Test
  fun `xlsx template round trip parses headers and rows`() {
    val out = ByteArrayOutputStream()
    ExcelWorkbookManager.writeMasterTemplateXlsx(out)
    val bytes = out.toByteArray()
    assertTrue(bytes.isNotEmpty())

    val parsed = ExcelWorkbookManager.parseSpreadsheet(
      ByteArrayInputStream(bytes),
      "Master_Consumer_Template.xlsx"
    )
    assertEquals(8, parsed.headers.size)
    assertEquals(3, parsed.rows.size)

    val mapping = ExcelWorkbookManager.autoDetectMapping(parsed.headers)
    val consumers = ExcelWorkbookManager.mapRowsToConsumers(parsed.rows, mapping)
    assertEquals(3, consumers.size)
    assertEquals("1045001289", consumers.first().consumerNo)
    assertEquals("Rajesh Kumar", consumers.first().mrName)
    assertEquals("Suresh Patel", consumers.first().consumerName)
  }

  @Test
  fun `autoDetectMapping never maps MR Name column to Consumer Name even when generic Name header is used`() {
    val headers = listOf("MR Name", "Consumer No", "Name", "Address", "Village", "Mobile", "DTR", "Meter")
    val mapping = ExcelWorkbookManager.autoDetectMapping(headers)
    assertEquals(0, mapping.mrNameIdx)
    assertEquals(1, mapping.consumerNoIdx)
    assertEquals(2, mapping.consumerNameIdx)
    assertNotEquals(mapping.mrNameIdx, mapping.consumerNameIdx)

    val rows = listOf(
      listOf("Mithun Basak", "900112233", "Ramesh Das", "Ward 2", "Barpeta Road", "9876501234", "DTR-09", "SM101")
    )
    val consumers = ExcelWorkbookManager.mapRowsToConsumers(rows, mapping)
    assertEquals(1, consumers.size)
    assertEquals("Mithun Basak", consumers.first().mrName)
    assertEquals("900112233", consumers.first().consumerNo)
    assertEquals("Ramesh Das", consumers.first().consumerName)
    assertEquals("Barpeta Road", consumers.first().masterVillage)
    assertEquals("9876501234", consumers.first().masterMobileNo)
    assertEquals("DTR-09", consumers.first().masterDtrNo)
  }
}
