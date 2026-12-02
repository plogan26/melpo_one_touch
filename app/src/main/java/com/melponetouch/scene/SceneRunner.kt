package com.melponetouch.scene

import com.melponetouch.ble.Target
import com.melponetouch.ble.Transmitter
import com.melponetouch.data.Scene
import com.melponetouch.data.SceneMode
import com.melponetouch.protocol.Fastcon
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

object ScenePlanner {
    /**
     * The commands that set up [scene]. If every known light gets exactly the same state, that
     * is one broadcast to BRMesh's "All" group (all lights change at the same instant);
     * otherwise one command per light.
     */
    fun plan(scene: Scene, known: List<Int>): List<Pair<Target, IntArray>> {
        val active = scene.active(known).toSortedMap()
        if (active.isEmpty()) return emptyList()
        val data = active.mapValues { (_, s) -> if (s.mode == SceneMode.OFF) Fastcon.lightOff() else s.color.at(s.brightness) }
        val same = data.values.map { it.toList() }.distinct().size == 1
        if (same && active.keys.containsAll(known)) return listOf(Target.ALL to data.values.first())
        return data.map { (id, d) -> Target.Light(id) to d }
    }
}

class SceneRunner(private val tx: Transmitter) {
    /**
     * Sends the scene twice (the lights never confirm, so a second round covers missed
     * packets) and waits until it has all gone out. Returns false if sending stalled.
     */
    suspend fun run(scene: Scene, known: List<Int>, rounds: Int = 2, timeoutMs: Long = 15_000): Boolean {
        val cmds = ScenePlanner.plan(scene, known)
        if (cmds.isEmpty()) return true
        repeat(rounds) {
            cmds.forEach { (target, data) -> tx.send(target, data) }
            withTimeoutOrNull(timeoutMs) { tx.idle.first { it } } ?: return false
        }
        return true
    }
}
