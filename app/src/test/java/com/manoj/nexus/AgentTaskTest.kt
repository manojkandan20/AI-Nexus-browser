package com.manoj.nexus

import com.manoj.nexus.ai.AgentTask
import com.manoj.nexus.ai.IntentEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentTaskTest {
    private val task = AgentTask.of(IntentEngine.offlinePlan("Find the best phone under ₹20,000"))

    @Test fun movesThroughEveryStepAndFinishes() {
        var t = task
        repeat(task.steps.size) { i -> assertEquals(i, t.current); t = t.mark(t.current, true) }
        assertTrue(t.finished)
        assertEquals("All ${task.steps.size} steps done", t.status)
    }

    @Test fun undoingAStepGoesBackToIt() {
        val t = task.mark(0, true).mark(1, true).mark(0, false)
        assertEquals(0, t.current)
        assertEquals(1, t.doneCount)
    }

    @Test fun aNamedPlaceIsNotAskedForAgain() {
        assertEquals("Coorg", IntentEngine.placeOf("plan a family trip to Coorg"))
        assertEquals("coorg", IntentEngine.placeOf("plan a trip to coorg under ₹20,000"))
        assertEquals("Sri Lanka", IntentEngine.placeOf("Plan a holiday in Sri Lanka for two"))
        assertTrue(IntentEngine.offlinePlan("plan a family trip to Coorg").steps.none { it.label == "Shortlist destinations" })
    }

    @Test fun noPlaceMeansNoGuess() {
        assertNull(IntentEngine.placeOf("Plan a three-day family trip under ₹20,000"))
        assertNull(IntentEngine.placeOf("Plan a trip in December"))
        assertNull(IntentEngine.placeOf("Move to Chennai"))
        assertNull(IntentEngine.placeOf("Plan a travel budget for students"))
        assertEquals("Shortlist destinations", IntentEngine.offlinePlan("Plan a three-day family trip under ₹20,000").steps.first().label)
    }
}
