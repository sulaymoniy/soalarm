package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.ui.DemoKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.lang.reflect.Modifier

class ChallengeDemoTest {
    /** Adding a challenge type without a demo fails here (the demo `when`s are exhaustive over DemoKind). */
    @Test
    fun everyChallengeTypeHasADemo() {
        val types = Challenge::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map { it.get(null) as String }
        assert(types.isNotEmpty())
        for (t in types) assertNotNull("No demo for challenge type $t", DemoKind.of(t))
        assertEquals(types.toSet(), DemoKind.entries.map { it.type }.toSet())
    }
}
