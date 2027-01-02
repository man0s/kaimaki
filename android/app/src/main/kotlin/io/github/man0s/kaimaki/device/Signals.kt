package io.github.man0s.kaimaki.device

/** What you hear and feel at the machine, where your eyes are on the cup. */
interface Signals {
    fun started()
    fun stopped()

    /** One notch */
    fun tick()

    /** The usual time has come */
    fun soon()

    /** Bells, for when both hands are busy */
    fun chime(notes: Int)

    /** The pump runs until [stopMachine]. @param pre Seconds during which it only wets the coffee, more quietly */
    fun startMachine(pre: Float)
    fun stopMachine()

    /** A hand frother runs until [stopFrother]. @param ice There are cubes in the cup */
    fun startFrother(ice: Boolean)
    fun stopFrother()
}

class DeviceSignals(private val haptics: Haptics, private val sounds: SoundPlayer) : Signals {
    override fun started() = haptics.start()
    override fun stopped() = haptics.stop()
    override fun tick() = haptics.tick()
    override fun soon() = haptics.soon()
    override fun chime(notes: Int) {
        haptics.bell(notes)
        sounds.chime(notes)
    }
    override fun startMachine(pre: Float) = sounds.startMachine(pre)
    override fun stopMachine() = sounds.stopMachine()
    override fun startFrother(ice: Boolean) = sounds.startFrother(ice)
    override fun stopFrother() = sounds.stopFrother()
}
