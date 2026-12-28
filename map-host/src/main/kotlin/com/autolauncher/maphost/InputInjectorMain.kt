package com.autolauncher.maphost

import android.annotation.SuppressLint
import android.hardware.input.InputManager
import android.os.Looper
import android.os.Process
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.lang.reflect.Method

/**
 * Ультрабыстрый root-daemon через `app_process`.
 * Бинарный протокол (без строк, split и GC) + приоритет THREAD_PRIORITY_URGENT_DISPLAY:
 * - magic byte: `0x4D` ('M') для MotionEvent, `0x51` ('Q') для выхода
 * - displayId (Int)
 * - action (Int)
 * - downTime (Long)
 * - eventTime (Long)
 * - count (Int, 1..10)
 * - [pointerId (Int), x (Float), y (Float)] * count
 */
object InputInjectorMain {
    private const val CMD_MOTION: Int = 0x4D
    private const val CMD_QUIT: Int = 0x51

    @SuppressLint("DiscouragedPrivateApi", "PrivateApi")
    @Suppress("DEPRECATION")
    @JvmStatic
    fun main(args: Array<String>) {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY) }
        if (Looper.getMainLooper() == null) {
            Looper.prepareMainLooper()
        }
        val imClass = InputManager::class.java
        val getInstance = imClass.getDeclaredMethod("getInstance").apply { isAccessible = true }
        val inputManager = getInstance.invoke(null) as InputManager
        val injectMethod: Method = imClass.getMethod(
            "injectInputEvent",
            InputEvent::class.java,
            Int::class.javaPrimitiveType,
        )
        val setDisplayId: Method? = runCatching {
            InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
        }.getOrNull()

        // Переиспользуемые массивы без аллокаций на каждый MOVE
        val propsPool = Array(10) {
            MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_FINGER }
        }
        val coordsPool = Array(10) {
            MotionEvent.PointerCoords().apply {
                pressure = 1f
                size = 1f
            }
        }

        // Сигнал готовности
        System.out.write(byteArrayOf('R'.code.toByte(), '\n'.code.toByte()))
        System.out.flush()

        val input = DataInputStream(BufferedInputStream(System.`in`, 1024))
        while (true) {
            val cmd = try {
                input.readUnsignedByte()
            } catch (_: Throwable) {
                break
            }
            if (cmd == CMD_QUIT) break
            if (cmd != CMD_MOTION) continue

            runCatching {
                val displayId = input.readInt()
                val action = input.readInt()
                val downTime = input.readLong()
                val eventTime = input.readLong()
                val count = input.readInt().coerceIn(1, 10)

                for (i in 0 until count) {
                    propsPool[i].id = input.readInt()
                    coordsPool[i].x = input.readFloat()
                    coordsPool[i].y = input.readFloat()
                }

                val event = MotionEvent.obtain(
                    downTime,
                    eventTime,
                    action,
                    count,
                    propsPool,
                    coordsPool,
                    0,
                    0,
                    1f,
                    1f,
                    0,
                    0,
                    InputDevice.SOURCE_TOUCHSCREEN,
                    0,
                )
                setDisplayId?.invoke(event, displayId)
                // INJECT_INPUT_EVENT_MODE_ASYNC = 0
                injectMethod.invoke(inputManager, event, 0)
                event.recycle()
            }
        }
    }
}
