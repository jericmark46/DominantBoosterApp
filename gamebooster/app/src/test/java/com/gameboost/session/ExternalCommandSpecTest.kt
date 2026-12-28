package com.gameboost.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalCommandSpecTest {

    @Test
    fun broadcastStartAcceptsValidPackageAndProfile() {
        val cmd = ExternalCommandSpec.parse(
            action = ExternalCommandSpec.ACTION_EXTERNAL_START,
            packageExtra = "com.mobile.legends",
            profileExtra = "pubg",
        )
        assertEquals(ExternalCommand.Type.START, cmd?.type)
        assertEquals("com.mobile.legends", cmd?.packageName)
        assertEquals("pubg", cmd?.profileId)
    }

    @Test
    fun stopIgnoresExtras() {
        val cmd = ExternalCommandSpec.parse(
            action = ExternalCommandSpec.ACTION_EXTERNAL_STOP,
            packageExtra = "com.mobile.legends",
            profileExtra = "mlbb",
        )
        assertEquals(ExternalCommand.Type.STOP, cmd?.type)
        assertNull(cmd?.packageName)
        assertNull(cmd?.profileId)
    }

    @Test
    fun invalidPackageAndProfileAreDroppedNotExecuted() {
        val cmd = ExternalCommandSpec.parse(
            action = ExternalCommandSpec.ACTION_EXTERNAL_TOGGLE,
            packageExtra = "bad;rm -rf /",
            profileExtra = "../../etc",
        )
        assertEquals(ExternalCommand.Type.TOGGLE, cmd?.type)
        assertNull(cmd?.packageName)
        assertNull(cmd?.profileId)
    }

    @Test
    fun deepLinksMapToStartAndStop() {
        val boost = ExternalCommandSpec.parse(
            action = "android.intent.action.VIEW",
            packageExtra = null,
            profileExtra = "freefire",
            deepLinkHost = "boost",
        )
        assertEquals(ExternalCommand.Type.START, boost?.type)
        assertEquals("freefire", boost?.profileId)

        val stop = ExternalCommandSpec.parse(
            action = "android.intent.action.VIEW",
            packageExtra = null,
            profileExtra = null,
            deepLinkHost = "stop",
        )
        assertEquals(ExternalCommand.Type.STOP, stop?.type)

        val unknown = ExternalCommandSpec.parse(
            action = "android.intent.action.VIEW",
            packageExtra = null,
            profileExtra = null,
            deepLinkHost = "hack",
        )
        assertNull(unknown)
    }

    @Test
    fun unrelatedActionsAreIgnored() {
        assertNull(ExternalCommandSpec.parse("com.example.SOMETHING", "com.a.b", "mlbb"))
        assertNull(ExternalCommandSpec.parse(null, null, null))
    }
}
