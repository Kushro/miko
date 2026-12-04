package eu.kanade.tachiyomi.util.waifu2x.schedule

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R2.8: when live enhancement pauses to keep reading smooth, and when it resumes. */
class ProtectionPolicyTest {

    private fun policy() = ProtectionPolicy(
        windowMs = 2_000L,
        slowFrameMs = 100L,
        slowFramesToPause = 3,
        blockedFrameMs = 500L,
        baseCooldownMs = 5_000L,
        maxCooldownMs = 20_000L,
        backoffResetMs = 60_000L,
    )

    @Test
    fun `smooth frames never pause`() {
        val p = policy()
        repeat(500) { p.onFrame(durationMs = 16, now = it * 16L, workActive = true) shouldBe false }
    }

    @Test
    fun `one blocked frame pauses at once`() {
        val p = policy()
        p.onFrame(durationMs = 800, now = 1_000, workActive = true) shouldBe true
    }

    @Test
    fun `three slow frames within the window pause`() {
        val p = policy()
        p.onFrame(150, now = 1_000, workActive = true) shouldBe false
        p.onFrame(150, now = 1_500, workActive = true) shouldBe false
        p.onFrame(150, now = 2_500, workActive = true) shouldBe true
    }

    @Test
    fun `slow frames spread beyond the window do not pause`() {
        val p = policy()
        p.onFrame(150, now = 0, workActive = true) shouldBe false
        p.onFrame(150, now = 2_500, workActive = true) shouldBe false
        p.onFrame(150, now = 5_000, workActive = true) shouldBe false
        p.onFrame(150, now = 7_500, workActive = true) shouldBe false
    }

    @Test
    fun `jank without enhancement work is not enhancement's fault`() {
        val p = policy()
        p.onFrame(2_000, now = 1_000, workActive = false) shouldBe false
        repeat(10) { p.onFrame(200, now = 1_000L + it, workActive = false) shouldBe false }
    }

    @Test
    fun `frames with an impossible duration are ignored`() {
        // R0.18: the phone logged "Davey! duration=9223348761425ms" for frames that never completed.
        val p = policy()
        p.onFrame(9_223_348_761_425L, now = 1_000, workActive = true) shouldBe false
        p.onFrame(ProtectionPolicy.IMPLAUSIBLE_FRAME_MS + 1, now = 1_100, workActive = true) shouldBe false
    }

    @Test
    fun `scrolling alone does not pause`() {
        // A long strip scrolled at 60 fps with an occasional 40 ms frame is normal reading.
        val p = policy()
        repeat(300) { i -> p.onFrame(if (i % 20 == 0) 40L else 16L, now = i * 16L, workActive = true) shouldBe false }
    }

    @Test
    fun `the work resumes after the cooldown without bad frames`() {
        val p = policy()
        p.onFrame(800, now = 1_000, workActive = true)
        p.tick(now = 5_999) shouldBe true
        p.resumeAt() shouldBe 6_000L
        p.tick(now = 6_000) shouldBe false
        p.resumeAt() shouldBe null
    }

    @Test
    fun `a bad frame during the pause pushes the resume back`() {
        val p = policy()
        p.onFrame(800, now = 1_000, workActive = true)
        p.onFrame(150, now = 4_000, workActive = true) shouldBe true
        p.tick(now = 6_000) shouldBe true
        p.tick(now = 9_000) shouldBe false
    }

    @Test
    fun `a pause right after a resume doubles the cooldown, up to the cap`() {
        val p = policy()
        p.onFrame(800, now = 0, workActive = true)
        p.cooldownMs shouldBe 5_000L
        p.tick(now = 5_000) shouldBe false

        p.onFrame(800, now = 6_000, workActive = true)
        p.cooldownMs shouldBe 10_000L
        p.tick(now = 16_000) shouldBe false

        p.onFrame(800, now = 17_000, workActive = true)
        p.cooldownMs shouldBe 20_000L
        p.tick(now = 37_000) shouldBe false

        p.onFrame(800, now = 38_000, workActive = true)
        p.cooldownMs shouldBe 20_000L
    }

    @Test
    fun `a pause long after the last resume starts from the base cooldown`() {
        val p = policy()
        p.onFrame(800, now = 0, workActive = true)
        p.tick(now = 5_000)
        p.onFrame(800, now = 6_000, workActive = true)
        p.cooldownMs shouldBe 10_000L
        p.tick(now = 16_000)

        p.onFrame(800, now = 16_000 + 60_000, workActive = true)
        p.cooldownMs shouldBe 5_000L
    }

    @Test
    fun `slow frames count only against on-device enhancement`() {
        ProtectionPolicy.framesCount(EnhancementMode.LOCAL) shouldBe true
        // A server's work is network wait: a slow swipe never pauses it.
        ProtectionPolicy.framesCount(EnhancementMode.REMOTE) shouldBe false
        ProtectionPolicy.framesCount(EnhancementMode.NONE) shouldBe false
    }

    @Test
    fun `severe heat pauses and holds the pause until it eases`() {
        val p = policy()
        p.onThermal(severe = true, now = 1_000) shouldBe true
        p.tick(now = 60_000) shouldBe true
        p.onThermal(severe = false, now = 61_000) shouldBe false
    }

    @Test
    fun `heat easing before the cooldown keeps the pause until the cooldown ends`() {
        val p = policy()
        p.onThermal(severe = true, now = 1_000)
        p.onThermal(severe = false, now = 2_000) shouldBe true
        p.tick(now = 6_000) shouldBe false
    }
}
