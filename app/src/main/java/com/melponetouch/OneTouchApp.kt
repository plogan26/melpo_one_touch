package com.melponetouch

import android.app.Application
import com.melponetouch.ble.KeySniffer
import com.melponetouch.ble.Transmitter
import com.melponetouch.data.Store
import com.melponetouch.scene.SceneRunner

class OneTouchApp : Application() {
    lateinit var store: Store; private set
    lateinit var transmitter: Transmitter; private set
    lateinit var sniffer: KeySniffer; private set
    lateinit var runner: SceneRunner; private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        transmitter = Transmitter(this, store)
        sniffer = KeySniffer(this)
        runner = SceneRunner(transmitter)
    }
}
