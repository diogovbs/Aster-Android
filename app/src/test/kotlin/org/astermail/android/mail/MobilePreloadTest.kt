//
// Aster Communications Inc.
//
// Copyright (c) 2026 Aster Communications Inc.
//
// This file is part of this project.
//
// This program is free software: you can redistribute it and/or modify
// it under the terms of the GNU Affero General Public License as published by
// the Free Software Foundation, either version 3 of the License, or
// (at your option) any later version.
//
// This program is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
// GNU Affero General Public License for more details.
//
// You should have received a copy of the GNU Affero General Public License
// along with this program. If not, see <https://www.gnu.org/licenses/>.

package org.astermail.android.mail

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.PowerManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobilePreloadTest {

    private fun allowed(
        metered: Boolean = true,
        setting: Boolean = true,
        roaming: Boolean = false,
        data_saver: Boolean = false,
        power_save: Boolean = false,
        online: Boolean = true,
    ): Boolean {
        val network = mockk<Network>()
        val capabilities = mockk<NetworkCapabilities> {
            every { hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING) } returns !roaming
        }
        val connectivity = mockk<ConnectivityManager> {
            every { activeNetwork } returns if (online) network else null
            every { isActiveNetworkMetered } returns metered
            every { restrictBackgroundStatus } returns if (data_saver) {
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
            } else {
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED
            }
            every { getNetworkCapabilities(network) } returns capabilities
        }
        val power = mockk<PowerManager> { every { isPowerSaveMode } returns power_save }
        val context = mockk<Context> {
            every { getSystemService(Context.POWER_SERVICE) } returns power
            every { getSystemService(Context.CONNECTIVITY_SERVICE) } returns connectivity
        }
        return message_preload_allowed(context) { setting }
    }

    @Test
    fun `wifi loads ahead whatever the setting says`() {
        assertTrue(allowed(metered = false, setting = false))
        assertTrue(allowed(metered = false, setting = true))
    }

    @Test
    fun `mobile data loads ahead only with the setting on`() {
        assertFalse(allowed(setting = false))
        assertTrue(allowed(setting = true))
    }

    @Test
    fun `the setting does not reach roaming or data saver`() {
        assertFalse(allowed(roaming = true))
        assertFalse(allowed(data_saver = true))
    }

    @Test
    fun `battery saver and no connection stop loading ahead`() {
        assertFalse(allowed(power_save = true))
        assertFalse(allowed(metered = false, power_save = true))
        assertFalse(allowed(online = false))
    }

    @Test
    fun `the setting starts off`() {
        val prefs = mockk<android.content.SharedPreferences> {
            every { getBoolean(any(), any()) } answers { secondArg() }
        }
        val context = mockk<Context> {
            every { applicationContext } returns this@mockk
            every { getSharedPreferences(any(), any()) } returns prefs
        }
        mobile_preload_pref.load(context)
        assertFalse(mobile_preload_pref.enabled.value)
    }
}
