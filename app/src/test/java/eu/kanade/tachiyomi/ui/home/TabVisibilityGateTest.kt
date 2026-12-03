package eu.kanade.tachiyomi.ui.home

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

/**
 * MIKO — R1.7b. The hidden-tab gate: no upstream subscription while the tab is hidden, the current
 * value once on re-entry, and nothing in between that could blank the screen.
 */
@Execution(ExecutionMode.CONCURRENT)
class TabVisibilityGateTest {

    private class Probe {
        val source = MutableStateFlow(1)
        var subscribers = 0
        val upstream: Flow<Int> = source
            .onStart { subscribers++ }
            .onCompletion { subscribers-- }
        val seen = mutableListOf<Int>()
    }

    private fun TestScope.collect(probe: Probe, gate: TabVisibilityGate) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            probe.upstream.whileTabVisible(gate).collect { probe.seen += it }
        }
        runCurrent()
    }

    @Test
    fun `starts open so the first composition does not wait for the effect`() = runTest {
        val gate = TabVisibilityGate(enabled = true)
        val probe = Probe()
        collect(probe, gate)

        gate.isVisible.value shouldBe true
        probe.subscribers shouldBe 1
        probe.seen shouldBe listOf(1)
    }

    @Test
    fun `hidden tab drops the subscription and re-entry emits only the current value`() = runTest {
        val gate = TabVisibilityGate(enabled = true)
        val probe = Probe()
        collect(probe, gate)

        gate.show()
        runCurrent()
        probe.subscribers shouldBe 1

        gate.hide()
        runCurrent()
        probe.subscribers shouldBe 0

        probe.source.value = 2
        probe.source.value = 3
        runCurrent()
        probe.seen shouldBe listOf(1)

        gate.show()
        runCurrent()
        probe.subscribers shouldBe 1
        probe.seen shouldBe listOf(1, 3)
    }

    @Test
    fun `an exiting composition does not close the gate under the entering one`() = runTest {
        val gate = TabVisibilityGate(enabled = true)
        val probe = Probe()
        collect(probe, gate)

        gate.show() // exiting composition of the tab
        gate.show() // entering composition of the same tab, during the fade
        gate.hide() // the exiting one is disposed
        runCurrent()

        gate.isVisible.value shouldBe true
        probe.subscribers shouldBe 1

        probe.source.value = 2
        runCurrent()
        probe.seen shouldBe listOf(1, 2)
    }

    @Test
    fun `an unbalanced hide never drives the holder count negative`() = runTest {
        val gate = TabVisibilityGate(enabled = true)

        gate.hide()
        gate.hide()
        gate.isVisible.value shouldBe false

        gate.show()
        gate.isVisible.value shouldBe true
    }

    @Test
    fun `a disabled gate is the identity`() = runTest {
        val gate = TabVisibilityGate(enabled = false)
        val probe = Probe()
        collect(probe, gate)

        gate.show()
        gate.hide()
        probe.source.value = 2
        runCurrent()

        probe.subscribers shouldBe 1
        probe.seen shouldBe listOf(1, 2)
    }
}
