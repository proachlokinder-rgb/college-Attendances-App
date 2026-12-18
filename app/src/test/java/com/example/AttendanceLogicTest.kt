package com.example

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SubjectEntity
import com.example.domain.AttendanceCalculator
import com.example.domain.AttendanceStatus
import com.example.portal.PortalAutoLoginScripts
import com.example.portal.SmartTableExtractor
import com.example.security.CredentialCipher
import com.example.security.PortalCredentialVault
import com.example.security.PortalCredentials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AttendanceLogicTest {

    private class TestXorCipher : CredentialCipher {
        override fun encrypt(plainText: String): String {
            val bytes = plainText.toByteArray(Charsets.UTF_8).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        }

        override fun decrypt(cipherPayload: String): String? {
            val bytes = Base64.decode(cipherPayload, Base64.NO_WRAP).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
            return String(bytes, Charsets.UTF_8)
        }
    }

    @Test
    fun overallWeightedPercentage_andRecoveryClasses_below75() {
        val subjects = listOf(
            SubjectEntity(id = 1, name = "Algorithms", attendedClasses = 14, totalClasses = 20),
            SubjectEntity(id = 2, name = "Operating Systems", attendedClasses = 12, totalClasses = 20),
        )
        val overall = AttendanceCalculator.calculateOverall(subjects, threshold = 75f, weightedOverall = true)
        assertEquals(65.0f, overall.overallPercentage, 0.01f)
        assertEquals(AttendanceStatus.CRITICAL, overall.status)
        assertEquals(2, overall.belowThresholdSubjects.size)
        assertEquals(16, overall.classesNeededForTarget)
        assertEquals(0, overall.safeToSkipCount)
    }

    @Test
    fun safeToSkipCount_above75() {
        val skip = AttendanceCalculator.safeToSkipForThreshold(attended = 36, total = 40, threshold = 75f)
        assertEquals(8, skip)
    }

    @Test
    fun smartTableExtractor_parsesWrappedJsonArray() {
        val rawJs = "\"[{\\\"name\\\":\\\"Linear Algebra\\\",\\\"code\\\":\\\"MA101\\\",\\\"attended\\\":22,\\\"total\\\":30},{\\\"name\\\":\\\"Physics\\\",\\\"code\\\":\\\"PH102\\\",\\\"attended\\\":18,\\\"total\\\":25}]\""
        val parsed = SmartTableExtractor.parseExtractionResult(rawJs)
        assertEquals(2, parsed.size)
        assertEquals("Linear Algebra", parsed[0].name)
        assertEquals(22, parsed[0].attended)
        assertEquals(30, parsed[0].total)
    }

    @Test
    fun normalizePortalUrl_addsHttpsAndRejectsUnsafeSchemes() {
        assertEquals("https://erp.college.edu/login", SmartTableExtractor.normalizePortalUrl("erp.college.edu/login"))
        assertEquals("http://192.168.1.10/student", SmartTableExtractor.normalizePortalUrl("http://192.168.1.10/student"))
        assertTrue(SmartTableExtractor.normalizePortalUrl("javascript:alert(1)").isEmpty())
    }

    @Test
    fun portalCredentialVault_savesLoadsAndClearsCredentials() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = PortalCredentialVault(context, TestXorCipher())
        vault.clearCredentials()
        assertFalse(vault.hasCredentials())

        val creds = PortalCredentials(
            loginUrl = "https://erp.college.edu/login",
            attendanceUrl = "https://erp.college.edu/attendance",
            studentId = "2024CS105",
            password = "p@ss\"word\\123",
        )
        vault.saveCredentials(creds)

        assertTrue(vault.hasCredentials())
        val loaded = vault.loadCredentials()
        assertEquals(creds, loaded)

        vault.clearCredentials()
        assertNull(vault.loadCredentials())
    }

    @Test
    fun autoLoginJs_safelyEscapesSpecialCharactersInCredentials() {
        val js = PortalAutoLoginScripts.buildFillAndSubmitJs(
            studentId = "user\"01",
            password = "pw\\';alert(1);//",
        )
        assertTrue(js.contains("\"user\\\"01\""))
        assertTrue(js.contains("\"pw\\\\';alert(1);\\/\\/\""))
    }
}
