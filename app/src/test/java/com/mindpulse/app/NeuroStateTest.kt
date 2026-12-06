package com.mindpulse.app

import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.NeuroState
import org.junit.Assert.assertEquals
import org.junit.Test

class NeuroStateTest {

    @Test
    fun `state transitions match 0-39 fresh 40-74 strained 75-99 cracking and 100 plus fried`() {
        val limit = 100
        assertEquals(NeuroState.FRESH, NeuroState.fromProgress(0, limit))
        assertEquals(NeuroState.FRESH, NeuroState.fromProgress(39, limit))
        assertEquals(NeuroState.STRAINED, NeuroState.fromProgress(40, limit))
        assertEquals(NeuroState.STRAINED, NeuroState.fromProgress(74, limit))
        assertEquals(NeuroState.CRACKING, NeuroState.fromProgress(75, limit))
        assertEquals(NeuroState.CRACKING, NeuroState.fromProgress(99, limit))
        assertEquals(NeuroState.FRIED, NeuroState.fromProgress(100, limit))
        assertEquals(NeuroState.FRIED, NeuroState.fromProgress(142, limit))
    }

    @Test
    fun `zero limit edge case handles fresh at zero and fried above zero`() {
        assertEquals(NeuroState.FRESH, NeuroState.fromProgress(0, 0))
        assertEquals(NeuroState.FRIED, NeuroState.fromProgress(1, 0))
    }

    @Test
    fun `avatarId fromName preserves v1_0_0 upgrade compatibility`() {
        assertEquals(AvatarId.MOCHI, AvatarId.fromName("PRISM"))
        assertEquals(AvatarId.NOVA, AvatarId.fromName("ORBIT"))
        assertEquals(AvatarId.KIBO, AvatarId.fromName("HEX"))
        assertEquals(AvatarId.ZUZU, AvatarId.fromName("ZUZU"))
        assertEquals(AvatarId.MOCHI, AvatarId.fromName("UNKNOWN"))
    }
}
