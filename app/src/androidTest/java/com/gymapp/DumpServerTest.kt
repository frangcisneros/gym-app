package com.gymapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.net.ServerSocket

/**
 * Servidor de dumps para el harness E2E: una sola conexion de accesibilidad y muchas lecturas.
 * El Python se conecta por adb forward tcp:7878 tcp:7878 y manda "dump" por conexion.
 */
@RunWith(AndroidJUnit4::class)
class DumpServerTest {
    @Test
    fun serveDumps() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        ServerSocket(7878).use { server ->
            while (true) {
                server.accept().use { socket ->
                    val command = socket.getInputStream().bufferedReader().readLine()
                    if (command == "quit") return
                    if (command != "dump") return@use
                    val out = ByteArrayOutputStream()
                    val started = System.nanoTime()
                    device.dumpWindowHierarchy(out)
                    val millis = (System.nanoTime() - started) / 1_000_000
                    val xml = out.toByteArray()
                    socket.getOutputStream().apply {
                        write("OK $millis ${xml.size}\n".toByteArray())
                        write(xml)
                        flush()
                    }
                }
            }
        }
    }
}
