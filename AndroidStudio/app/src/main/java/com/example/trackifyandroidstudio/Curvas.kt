package com.example.trackifyandroidstudio

/** Una curva de la ruta. La velocidad y el kilómetro son los del momento en que más se inclinó. */
class Curva(val izquierda: Boolean, val puntos: List<PuntoKm>) {
    val maximo: PuntoKm = puntos.maxBy { it.punto.inclinacion }
    val grados: Double get() = maximo.punto.inclinacion
    val velocidad: Double get() = maximo.punto.velocidad
    val km: Double get() = maximo.km
    val desde: Double get() = puntos.first().km
    val hasta: Double get() = puntos.last().km

    /** "← 32°" o "38° →" */
    val texto: String get() = Formato.gradosEnteros(grados).let { if (izquierda) "← $it" else "$it →" }
}

/** Con menos, no se cuenta como curva. */
private const val GRADOS_CURVA = 15.0

/** Una curva no se acaba hasta bajar de aquí: con un solo límite, una que baila alrededor de 15° contaría varias veces. */
private const val GRADOS_FIN = 8.0

/** Las curvas de la ruta, en orden. Las rutas que no guardan el lado no tienen ninguna. */
fun curvasDe(recorrido: List<PuntoKm>): List<Curva> {
    val curvas = mutableListOf<Curva>()
    val abierta = mutableListOf<PuntoKm>()
    fun cerrar() {
        if (abierta.any { it.punto.inclinacion >= GRADOS_CURVA }) {
            curvas += Curva(abierta[0].punto.lado == "IZQUIERDA", abierta.toList())
        }
        abierta.clear()
    }
    for (p in recorrido) {
        val lado = p.punto.lado
        if (p.corte || (abierta.isNotEmpty() && abierta[0].punto.lado != lado)) cerrar()
        if (lado == null || p.punto.inclinacion < GRADOS_FIN) cerrar() else abierta += p
    }
    cerrar()
    return curvas
}
