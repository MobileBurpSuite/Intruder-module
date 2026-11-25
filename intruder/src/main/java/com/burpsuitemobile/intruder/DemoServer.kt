package com.burpsuitemobile.intruder

object DemoServer {
    @JvmStatic
    fun main(args: Array<String>) {
        startDemoServer(8080)
        println("Servidor de prueba en http://127.0.0.1:8080 (detenlo con el cuadrado rojo)")
        Thread.currentThread().join()
    }
}