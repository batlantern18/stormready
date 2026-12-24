package com.stormready.android.data

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class QrTransferTest {
  private val plan = Plan(onboarded = true, people = 3, days = 7)

  @Test
  fun envelopeJsonProducesAndroidPlanEnvelope() {
    val text = QrTransfer.envelopeJson(plan)
    assertTrue(text.contains("stormready-android-plan"))
    val parsed = assertNotNull(QrTransfer.parseEnvelope(text))
    assertEquals(plan.onboarded, parsed.onboarded)
    assertEquals(plan.people, parsed.people)
  }

  @Test
  fun envelopeJsonCompactStripsPersonalData() {
    val planWithZone = plan.copy(
      zone = "Miami-Dade",
      zoneCounty = "Dade",
      zoneStatus = "active",
      zoneSource = "manual",
      zoneCheckedAt = 1234L,
      zoneNotes = "note",
      zoneSourceUrl = "https://example.com",
      darkTheme = true,
      remindersEnabled = true,
      refillRemindersEnabled = true,
    )
    val parsed = QrTransfer.parseEnvelope(QrTransfer.envelopeJson(planWithZone))!!
    assertEquals("", parsed.zone)
    assertEquals("", parsed.zoneCounty)
    assertEquals("", parsed.zoneStatus)
    assertEquals("", parsed.zoneNotes)
    assertEquals("none", parsed.zoneSource)
    assertEquals(0L, parsed.zoneCheckedAt)
    assertEquals(false, parsed.darkTheme)
    assertEquals(false, parsed.remindersEnabled)
    assertEquals(false, parsed.refillRemindersEnabled)
  }

  @Test
  fun envelopeJsonKeepsZoneWhenNotCompact() {
    val planWithZone = plan.copy(zone = "Miami-Dade", zoneCounty = "Dade", zoneStatus = "active", zoneSource = "manual", zoneCheckedAt = 1234L)
    val parsed = QrTransfer.parseEnvelope(QrTransfer.envelopeJson(planWithZone, compact = false))!!
    assertEquals("Miami-Dade", parsed.zone)
    assertEquals("Dade", parsed.zoneCounty)
    assertEquals("active", parsed.zoneStatus)
    assertEquals("manual", parsed.zoneSource)
    assertEquals(1234L, parsed.zoneCheckedAt)
  }

  @Test
  fun makeFramesSplitsLargePayloadIntoNumberedChunks() {
    val json = "A".repeat(1200)
    val frames = QrTransfer.makeFrames(json, "sess1")
    assertEquals(3, frames.size)
    assertEquals("SRP1:sess1:1:3:" + "A".repeat(500), frames[0])
    assertEquals("SRP1:sess1:2:3:" + "A".repeat(500), frames[1])
    assertEquals("SRP1:sess1:3:3:" + "A".repeat(200), frames[2])
    for (index in frames.indices) {
      val frame = assertNotNull(QrTransfer.parseFrame(frames[index]))
      assertEquals(index + 1, frame.index)
      assertEquals(3, frame.total)
    }
    val assembled = QrTransfer.assemble(frames.withIndex().associate { it.index + 1 to it.value }, 3)
    assertEquals(frames.joinToString(""), assembled)
  }

  @Test
  fun makeFramesRejectsInvalidSessionId() {
    assertFailsWith(IllegalArgumentException::class) { QrTransfer.makeFrames("A".repeat(10), "bad session") }
  }

  @Test
  fun makeFramesRejectsPayloadOverMaxParts() {
    assertFailsWith(IllegalStateException::class) { QrTransfer.makeFrames("A".repeat(180 * 500 + 1), "sess1") }
  }

  @Test
  fun parseFrameValidatesShape() {
    val frame = assertNotNull(QrTransfer.parseFrame("SRP1:sess1:1:2:hello"))
    assertEquals("sess1", frame.sessionId)
    assertEquals(1, frame.index)
    assertEquals(2, frame.total)
    assertEquals("hello", frame.chunk)

    assertNull(QrTransfer.parseFrame("SRP1:sess1:1:1:"))
    assertNull(QrTransfer.parseFrame("SRP1:sess1:2:1:hello"))
    assertNull(QrTransfer.parseFrame("SRP1:sess1:1:0:hello"))
    assertNull(QrTransfer.parseFrame("SRP1:sess1:x:1:hello"))
    assertNull(QrTransfer.parseFrame("XXX:sess1:1:1:hello"))
    assertNull(QrTransfer.parseFrame("SRP1:bad session:1:1:hello"))
    assertNull(QrTransfer.parseFrame("SRP1:sess1:1:1:" + "A".repeat(501)))
  }

  @Test
  fun assembleRequiresCompleteFrameSet() {
    val frames = listOf("SRP1:sess1:1:2:hello", "SRP1:sess1:2:2:world")
    val complete = QrTransfer.assemble(frames.withIndex().associate { it.index + 1 to it.value }, 2)
    assertEquals(frames.joinToString(""), complete)

    val incomplete = QrTransfer.assemble(frames.withIndex().associate { it.index + 1 to it.value }, 3)
    assertNull(incomplete)
  }

  @Test
  fun parseEnvelopeRejectsInvalidInput() {
    assertNull(QrTransfer.parseEnvelope("not json"))
    assertNull(QrTransfer.parseEnvelope("""{"format":"other","version":1,"exportedAt":"x","plan":{}}"""))
  }
}
