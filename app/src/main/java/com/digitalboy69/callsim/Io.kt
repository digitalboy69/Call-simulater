package com.digitalboy69.callsim

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** One background thread for all call-log work, so writes always finish before the next read. */
object Io {
    val ex: ExecutorService = Executors.newSingleThreadExecutor()
}
