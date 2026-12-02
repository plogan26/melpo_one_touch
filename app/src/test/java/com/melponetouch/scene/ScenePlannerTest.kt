package com.melponetouch.scene

import com.melponetouch.ble.Target
import com.melponetouch.data.LightColor
import com.melponetouch.data.Scene
import com.melponetouch.data.SceneLight
import com.melponetouch.data.SceneMode
import com.melponetouch.protocol.Fastcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenePlannerTest {
    private val red = LightColor.custom(255, 0, 0)
    private val known = listOf(1, 2, 3)

    @Test fun sameStateForEveryLightIsOneAllGroupBroadcast() {
        val s = Scene("a", "All red", known.associateWith { SceneLight(SceneMode.ON, red, 0.5f) })
        val plan = ScenePlanner.plan(s, known)
        assertEquals(1, plan.size)
        assertEquals(Target.ALL, plan[0].first)
        assertEquals(red.at(0.5f).toList(), plan[0].second.toList())
    }

    @Test fun mixedStatesGoToEachLightAndSkipIsLeftAlone() {
        val s = Scene("b", "Mixed", mapOf(
            1 to SceneLight(SceneMode.ON, red, 1f),
            2 to SceneLight(SceneMode.OFF),
            3 to SceneLight(SceneMode.SKIP, red, 1f),
        ))
        val plan = ScenePlanner.plan(s, known)
        assertEquals(listOf<Target>(Target.Light(1), Target.Light(2)), plan.map { it.first })
        assertEquals(Fastcon.lightOff().toList(), plan[1].second.toList())
    }

    @Test fun sameStateButNotEveryLightIsNotAGroupBroadcast() {
        val s = Scene("c", "Two", mapOf(1 to SceneLight(SceneMode.OFF), 2 to SceneLight(SceneMode.OFF)))
        assertTrue(ScenePlanner.plan(s, known).none { it.first == Target.ALL })
    }

    @Test fun removedLightsAreIgnored() {
        val s = Scene("d", "Old", mapOf(9 to SceneLight(SceneMode.ON, red, 1f)))
        assertTrue(ScenePlanner.plan(s, known).isEmpty())
    }
}
