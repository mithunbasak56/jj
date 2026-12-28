package com.example

import com.example.data.excel.ExcelWorkbookManager
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.CloudMasterAdmin
import com.example.data.remote.CloudMrAccount
import com.example.data.remote.MASTER_ADMIN_EMAIL
import com.example.data.remote.MrCredentialCrypto
import com.example.data.remote.ReviewStatus
import com.example.data.remote.buildAllocationDocId
import com.example.data.remote.buildMrRosterId
import com.example.data.remote.isMasterAdminAccount
import com.example.data.remote.isValidMasterEmail
import com.example.data.remote.isValidMrLoginId
import com.example.data.remote.normalizeMasterEmail
import com.example.data.remote.normalizeMrLoginId
import com.example.ui.auth.PendingMrPortalRequest
import com.example.ui.screens.MrDashboardFilter
import com.example.ui.screens.computeMrDashboardSummary
import com.example.ui.screens.filterMrDashboardConsumers
import com.example.ui.screens.findMatchingMrAccount
import com.example.ui.screens.generateSecureMrPassword
import com.example.ui.screens.suggestUniqueMrLoginId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun autoDetectMapping_separatesMrNameFromConsumerName() {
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

  @Test
  fun csvImport_preservesExactConsumerDetails() {
    val csv = "MR Name,Consumer No,Consumer Name,Address,Village,Mobile No,DTR No,Category,Load,Connection Status\n" +
      "Anil Bora,10550011,Kamal Kalita,Main Road,Barpeta,9864011223,DTR-BP-12,DOM,2.0 kW,Running\n"
    val parsed = ExcelWorkbookManager.parseSpreadsheet(
      ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)),
      "master.csv"
    )
    val mapping = ExcelWorkbookManager.autoDetectMapping(parsed.headers)
    val consumers = ExcelWorkbookManager.mapRowsToConsumers(parsed.rows, mapping)
    assertEquals(1, consumers.size)
    val c = consumers.first()
    assertEquals("Anil Bora", c.mrName)
    assertEquals("10550011", c.consumerNo)
    assertEquals("Kamal Kalita", c.consumerName)
    assertEquals("DOM", c.masterCategory)
    assertEquals("2.0 kW", c.masterLoad)
    assertEquals("Running", c.masterConnectionStatus)
  }

  @Test
  fun mrCredentialCrypto_roundTripAndWrongPasswordRejection() {
    val bundle = MrCredentialCrypto.createCredentialBundle("Barpeta@2026")
    assertTrue(bundle.bucketKey.length in 32..64)
    assertTrue(bundle.passwordVerifier.length == 64)

    val unlocked = MrCredentialCrypto.verifyAndDecryptBucketKey(
      rawPassword = "Barpeta@2026",
      passwordSalt = bundle.passwordSalt,
      expectedVerifierHex = bundle.passwordVerifier,
      encryptedBucketKey = bundle.encryptedBucketKey
    )
    assertEquals(bundle.bucketKey, unlocked)

    val wrong = MrCredentialCrypto.verifyAndDecryptBucketKey(
      rawPassword = "WrongPassword",
      passwordSalt = bundle.passwordSalt,
      expectedVerifierHex = bundle.passwordVerifier,
      encryptedBucketKey = bundle.encryptedBucketKey
    )
    assertNull(wrong)

    val rotated = MrCredentialCrypto.createCredentialBundle(
      rawPassword = "NewPassword#99",
      existingBucketKey = bundle.bucketKey
    )
    assertEquals(bundle.bucketKey, rotated.bucketKey)
    assertNotEquals(bundle.passwordVerifier, rotated.passwordVerifier)
    val unlockedRotated = MrCredentialCrypto.verifyAndDecryptBucketKey(
      rawPassword = "NewPassword#99",
      passwordSalt = rotated.passwordSalt,
      expectedVerifierHex = rotated.passwordVerifier,
      encryptedBucketKey = rotated.encryptedBucketKey
    )
    assertNotNull(unlockedRotated)
    assertEquals(bundle.bucketKey, unlockedRotated)
  }

  @Test
  fun mrLoginIdValidation_enforcesSafeFormat() {
    assertEquals("mr_rajesh_01", normalizeMrLoginId("  MR Rajesh 01 "))
    assertTrue(isValidMrLoginId("mr_rajesh_01"))
    assertFalse(isValidMrLoginId("ab"))
    assertFalse(isValidMrLoginId("MR_CAPS"))
    assertTrue(buildAllocationDocId("1045/0012-89").matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")))
  }

  @Test
  fun perMrCredentialHelpers_generateUniqueIdsAndPasswords() {
    val first = suggestUniqueMrLoginId("Rajesh Kumar", emptySet())
    assertEquals("mr_rajesh_kumar", first)
    assertTrue(isValidMrLoginId(first))

    val second = suggestUniqueMrLoginId("Rajesh Kumar", setOf(first))
    assertEquals("mr_rajesh_kumar_2", second)
    assertTrue(isValidMrLoginId(second))

    val pwd = generateSecureMrPassword(8)
    assertEquals(8, pwd.length)
    assertFalse(pwd.contains(' '))

    val accounts = listOf(CloudMrAccount(mrLoginId = "mr_rajesh_kumar", mrName = "Rajesh Kumar"))
    assertNotNull(findMatchingMrAccount("rajesh kumar", accounts))
    assertNull(findMatchingMrAccount("Anil Bora", accounts))
  }

  @Test
  fun mrDashboardSummaryAndFiltering_prioritizesRecheckAndPending() {
    val cPending = ConsumerEntity(
      id = 1L,
      mrName = "Rajesh",
      consumerNo = "1001",
      consumerName = "Arup Das",
      masterVillage = "Barpeta",
      isVisited = false
    )
    val cRecheck = ConsumerEntity(
      id = 2L,
      mrName = "Rajesh",
      consumerNo = "1002",
      consumerName = "Bikash Roy",
      masterVillage = "Howly",
      isVisited = true,
      connectionStatus = ConnectionStatus.RUNNING.code
    )
    val cVerified = ConsumerEntity(
      id = 3L,
      mrName = "Rajesh",
      consumerNo = "1003",
      consumerName = "Chandan Nath",
      masterVillage = "Sorbhog",
      isVisited = true,
      connectionStatus = ConnectionStatus.TDC.code
    )
    val cUnsynced = ConsumerEntity(
      id = 4L,
      mrName = "Rajesh",
      consumerNo = "1004",
      consumerName = "Dipak Kalita",
      masterVillage = "Pathsala",
      isVisited = true,
      connectionStatus = ConnectionStatus.RUNNING.code
    )

    val cloudMap = mapOf(
      "1002" to CloudFieldResponse(consumerNo = "1002", reviewStatus = ReviewStatus.RECHECK.code),
      "1003" to CloudFieldResponse(consumerNo = "1003", reviewStatus = ReviewStatus.VERIFIED.code)
    )

    val summary = computeMrDashboardSummary(listOf(cPending, cRecheck, cVerified, cUnsynced), cloudMap)
    assertEquals(4, summary.total)
    assertEquals(3, summary.visited)
    assertEquals(1, summary.pending)
    assertEquals(2, summary.running)
    assertEquals(1, summary.tdc)
    assertEquals(1, summary.recheckCount)
    assertEquals(1, summary.verifiedCount)
    assertEquals(1, summary.unsyncedCount)
    assertEquals(75, summary.completionPercent)

    val orderedAll = filterMrDashboardConsumers(
      consumers = listOf(cVerified, cPending, cRecheck),
      cloudByConsumerNo = cloudMap,
      filter = MrDashboardFilter.ALL,
      query = ""
    )
    assertEquals(listOf("1002", "1001", "1003"), orderedAll.map { it.consumerNo })

    val recheckOnly = filterMrDashboardConsumers(
      consumers = listOf(cVerified, cPending, cRecheck),
      cloudByConsumerNo = cloudMap,
      filter = MrDashboardFilter.RECHECK,
      query = "howly"
    )
    assertEquals(listOf("1002"), recheckOnly.map { it.consumerNo })
  }

  @Test
  fun mrRosterIdAndSelfCredentialDefaults_areDeterministicAndRuleSafe() {
    val id1 = buildMrRosterId("Rajesh Kumar")
    val id2 = buildMrRosterId("  rajesh   kumar ")
    assertEquals(id1, id2)
    assertTrue(isValidMrLoginId(id1))
    assertTrue(isValidMrLoginId(buildMrRosterId("A")))

    val defaultAcc = CloudMrAccount(mrLoginId = "rajesh01", mrName = "Rajesh Kumar")
    assertEquals("MASTER", defaultAcc.credentialSource)
    assertEquals("", defaultAcc.ownerUid)

    val pending = PendingMrPortalRequest(
      mrLoginId = "rajesh_my",
      mrPassword = "secret",
      isSelfCreate = true,
      mrName = "Rajesh Kumar",
      rosterId = id1
    )
    assertTrue(pending.isSelfCreate)
    assertFalse(pending.openCreateModeOnly)
    assertEquals("Rajesh Kumar", pending.mrName)

    val dropdownShortcut = PendingMrPortalRequest(
      mrLoginId = "",
      mrPassword = "",
      openCreateModeOnly = true
    )
    assertTrue(dropdownShortcut.openCreateModeOnly)
  }

  @Test
  fun masterAdminEmailValidation_normalizesAndValidatesEmails() {
    assertEquals("newmaster@gmail.com", normalizeMasterEmail("  NewMaster@Gmail.COM "))
    assertTrue(isValidMasterEmail(normalizeMasterEmail("Barpeta.Admin+01@gmail.com")))
    assertFalse(isValidMasterEmail("not-an-email"))
    assertFalse(isValidMasterEmail("bad@email"))
    assertFalse(isValidMasterEmail("user with spaces@gmail.com"))

    assertTrue(isMasterAdminAccount("MithunBasak56@gmail.com", emailVerified = true))
    assertFalse(isMasterAdminAccount(MASTER_ADMIN_EMAIL, emailVerified = false))

    val admin = CloudMasterAdmin(
      email = "newmaster@gmail.com",
      displayName = "New Master",
      active = true,
      isPrimary = true
    )
    assertTrue(admin.active)
    assertTrue(admin.isPrimary)
  }
}
