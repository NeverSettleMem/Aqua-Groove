package com.aqua.groove.playback

/**
 * Lightweight bridge allowing [PlaybackService]'s ForwardingPlayer to dispatch
 * system-level Previous/Next transport events (from Android notifications, lock screen,
 * Bluetooth headsets, Xiaomi HyperIsland, OPPO Fluid Cloud, and vivo Atomic Island)
 * directly to [PlaybackController]'s queue manager.
 */
object PlaybackServiceBridge {
    @Volatile
    var onSkipNext: (() -> Unit)? = null

    @Volatile
    var onSkipPrevious: (() -> Unit)? = null

    @Volatile
    var hasQueue: () -> Boolean = { false }
}
