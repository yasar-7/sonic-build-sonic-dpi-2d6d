package com.example

import com.example.ai.SonicOfflineAiEngine
import com.example.extensions.ExtensionManager
import com.example.reader.FileFormatEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SonicCoreUnitTest {

    @Test
    fun elfHeader_isDecodedAccurately() {
        val elf = ByteArray(128)
        elf[0] = 0x7F; elf[1] = 'E'.code.toByte(); elf[2] = 'L'.code.toByte(); elf[3] = 'F'.code.toByte()
        elf[4] = 2 // ELF64
        elf[5] = 1 // LE
        elf[16] = 3 // ET_DYN (.so)
        elf[18] = 0xB7.toByte() // ARM64
        val msg = "sonic_rodata=100".toByteArray(Charsets.US_ASCII)
        System.arraycopy(msg, 0, elf, 64, msg.size)

        val report = SonicOfflineAiEngine.analyzeFile("mystery.bin", elf)
        assertTrue(report.detected.isBinary)
        assertFalse(report.detected.extensionMatchesContent)
        assertNotNull(report.elfInfo)
        assertEquals("ARM64 (aarch64)", report.elfInfo!!.machineArch)
        assertTrue(report.printableStrings.any { it.second.contains("sonic_rodata=100") })
    }

    @Test
    fun naturalLanguageChange_createsProposalAndDiff() {
        val json = """{"dpi": 100, "fps": 90}"""
        val bytes = json.toByteArray(Charsets.UTF_8)
        val report = SonicOfflineAiEngine.analyzeFile("config.json", bytes)

        val (reply, prop) = SonicOfflineAiEngine.answerNaturalLanguageQuery("Change 100 to 200", report, json)
        assertTrue(reply.contains("1"))
        assertNotNull(prop)
        val updated = SonicOfflineAiEngine.applySelectedReplacements(
            json, prop!!.oldValue, prop.newValue, prop.matches.map { it.id }.toSet(), prop.matches
        )
        assertTrue(updated.contains("200"))
        val diff = SonicOfflineAiEngine.computeDiff(json, updated)
        assertTrue(diff.any { it.kind == "REMOVED" } && diff.any { it.kind == "ADDED" })
    }

    @Test
    fun extensionValidator_blocksUnsafeExecutionAndAllowsReadOnly() {
        val bad = """{"id":"bad.ext","name":"Bad","engineType":"DEX_EXEC","extensions":["dex"]}"""
        assertFalse(ExtensionManager.parseAndValidateManifest(bad).valid)

        val badPerm = """{"id":"bad.perm","name":"Bad","engineType":"TEXT_CODE","extensions":["txt"],"permissions":["DYNAMIC_EXEC"]}"""
        assertFalse(ExtensionManager.parseAndValidateManifest(badPerm).valid)

        val good = """{"id":"good.ext","name":"Shader Pack","engineType":"TEXT_CODE","extensions":["glsl","frag"],"permissions":["READ_ONLY"]}"""
        val res = ExtensionManager.parseAndValidateManifest(good)
        assertTrue(res.valid)
        assertEquals("glsl,frag", res.extension!!.supportedExtensionsCsv)
    }

    @Test
    fun csvParser_handlesQuotedCells() {
        val rows = FileFormatEngine.parseCsv("Name,Note\n\"Alpha\",\"High, DPI\"\nBeta,480")
        assertEquals(3, rows.size)
        assertEquals("High, DPI", rows[1][1])
    }

    @Test
    fun registrySearch_matchesRequiredExamplesAndContainsAll22Modules() {
        assertEquals(22, com.example.guidance.SonicRegistry.featureDirectory.size)

        val shizukuHits = com.example.guidance.SonicRegistry.searchSettings("Shizuku")
        assertTrue(shizukuHits.size >= 3)
        assertTrue(shizukuHits.any { it.name.contains("Shizuku Authorization") })

        val floatingHits = com.example.guidance.SonicRegistry.searchSettings("Floating")
        assertTrue(floatingHits.size >= 3)

        val screenOffHits = com.example.guidance.SonicRegistry.searchSettings("Screen off")
        assertTrue(screenOffHits.any { it.name.contains("Screen-off Restoration") })
        assertTrue(screenOffHits.any { it.name.contains("Restoration Delay") })
        assertTrue(screenOffHits.any { it.name.contains("Screen-on Cancellation") })

        val fontHits = com.example.guidance.SonicRegistry.searchSettings("Font")
        assertTrue(fontHits.isNotEmpty())

        val smartSo = com.example.guidance.SonicRegistry.smartFindFeatures("How do I open a .so file?")
        assertTrue(smartSo.isNotEmpty())
        assertTrue(smartSo.first().feature.name.contains("File", ignoreCase = true) || smartSo.first().feature.name.contains("AI", ignoreCase = true))

        val smartShizuku = com.example.guidance.SonicRegistry.smartFindFeatures("How do I connect Shizuku?")
        assertTrue(smartShizuku.first().feature.name.contains("Shizuku", ignoreCase = true))
    }
}
