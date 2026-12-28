package com.dremarc.juegoderitmo

object FusionDeNotas {
    const val MARGEN_MS = 70
    const val MAX_VOTOS = 15
    const val CONFIANZA_MINIMA = 0.6f
    const val BUCKETS_POR_VENTANA = 10
    const val MIN_BUCKETS_SOLAPADOS = 4
    const val MIN_NOTAS_PARA_TASA = 8
    const val TASA_MINIMA = 0.35f
    const val DEDUPE_MS = 60
    const val RECHAZO_CONFIANZA = -1
    const val RECHAZO_ALINEACION = -2

    const val RITMO_IGUAL = 0
    const val RITMO_FUSIONADO = 1
    const val RITMO_REEMPLAZADO = 2
    const val TOLERANCIA_DE_PERIODO = 0.02
    const val TOLERANCIA_DE_FASE = 0.12
    const val SALTO_DE_CONFIANZA_PARA_REEMPLAZAR = 20
    const val MAX_ESCUCHAS_DE_PESO = 8

    fun bit(m: ByteArray, b: Int): Boolean = b >= 0 && (b shr 3) < m.size && (m[b shr 3].toInt() and (1 shl (b and 7))) != 0

    fun unirMascaras(a: ByteArray, b: ByteArray, salida: ByteArray) {
        for (i in salida.indices) {
            val x = if (i < a.size) a[i].toInt() else 0
            val y = if (i < b.size) b[i].toInt() else 0
            salida[i] = (x or y).toByte()
        }
    }

    fun contarBits(m: ByteArray, buckets: Int): Int {
        var c = 0
        for (b in 0 until buckets) if (bit(m, b)) c++
        return c
    }

    fun cobertura(m: ByteArray, duracionMs: Int): Float {
        val buckets = (duracionMs + 999) / 1000
        if (buckets <= 0) return 0f
        return contarBits(m, buckets).toFloat() / buckets
    }

    fun porcentaje(m: ByteArray, duracionMs: Int): Int {
        val buckets = (duracionMs + 999) / 1000
        if (m.isEmpty() || buckets <= 0) return -1
        return porcentajeDe(contarBits(m, buckets), buckets)
    }

    fun porcentajeDe(cubiertos: Int, buckets: Int): Int {
        if (cubiertos == 0) return 0
        if (cubiertos == buckets) return 100
        return (cubiertos * 100L / buckets).toInt().coerceIn(1, 99)
    }

    const val MAX_NUDGE_MS = 15
    const val VOTOS_PARA_ESTABLE = 4

    fun reforzar(
        gT: IntArray,
        gK: ByteArray,
        gV: ByteArray,
        gN: Int,
        cT: IntArray,
        cK: ByteArray,
        cD: IntArray,
        cN: Int,
    ): Int {
        val tocada = BooleanArray(gN)
        var reforzadas = 0
        for (c in 0 until cN) {
            var j = primeroDesde(gT, gN, cT[c] - MARGEN_MS)
            var mejor = -1
            var mejorD = Int.MAX_VALUE
            while (j < gN && gT[j] <= cT[c] + MARGEN_MS) {
                if (!tocada[j] && gK[j] == cK[c]) {
                    val d = Math.abs(gT[j] - cT[c])
                    if (d < mejorD) {
                        mejorD = d
                        mejor = j
                    }
                }
                j++
            }
            if (mejor < 0) continue
            tocada[mejor] = true
            val p = maxOf(gV[mejor].toInt(), 1)
            if (p < VOTOS_PARA_ESTABLE) {
                val paso = Math.round(cD[c].coerceIn(-MAX_NUDGE_MS, MAX_NUDGE_MS).toDouble() / (p + 1)).toInt()
                val minimo = if (mejor > 0) gT[mejor - 1] else 0
                val maximo = if (mejor + 1 < gN) gT[mejor + 1] else Int.MAX_VALUE
                gT[mejor] = (gT[mejor] + paso).coerceIn(minimo, maximo)
            }
            gV[mejor] = minOf(MAX_VOTOS, p + 1).toByte()
            reforzadas++
        }
        return reforzadas
    }

    fun reforzarOidas(
        gT: IntArray,
        gK: ByteArray,
        gV: ByteArray,
        gD: ByteArray?,
        gN: Int,
        cT: IntArray,
        cK: ByteArray,
        cN: Int,
        duracionMs: Int,
        maxNotas: Int,
        outT: IntArray,
        outK: ByteArray,
        outV: ByteArray,
        outD: ByteArray,
        cuenta: IntArray,
    ): Int {
        val marca = BooleanArray(gN + cN + 1)
        for (i in 0 until gN) {
            outT[i] = gT[i]
            outK[i] = gK[i]
            outV[i] = maxOf(gV[i].toInt(), 1).toByte()
            outD[i] = if (gD != null && i < gD.size) gD[i] else 0
        }
        var n = gN
        var reforzadas = 0
        var anadidas = 0
        for (c in 0 until cN) {
            val t = cT[c]
            val k = cK[c].toInt()
            if (t < 0 || t > duracionMs || k < 0 || k > 2) continue
            val j = cercana(outT, outK, n, t, cK[c])
            if (j >= 0) {
                if (marca[j]) continue
                marca[j] = true
                val p = outV[j].toInt()
                if (p < VOTOS_PARA_ESTABLE) {
                    val paso = Math.round((t - outT[j]).coerceIn(-MAX_NUDGE_MS, MAX_NUDGE_MS).toDouble() / (p + 1)).toInt()
                    val minimo = if (j > 0) outT[j - 1] else 0
                    val maximo = if (j + 1 < n) outT[j + 1] else Int.MAX_VALUE
                    outT[j] = (outT[j] + paso).coerceIn(minimo, maximo)
                }
                outV[j] = minOf(MAX_VOTOS, p + 1).toByte()
                reforzadas++
            } else if (n < maxNotas) {
                val p = primeroDesde(outT, n, t + 1)
                val resto = n - p
                if (resto > 0) {
                    System.arraycopy(outT, p, outT, p + 1, resto)
                    System.arraycopy(outK, p, outK, p + 1, resto)
                    System.arraycopy(outV, p, outV, p + 1, resto)
                    System.arraycopy(outD, p, outD, p + 1, resto)
                    System.arraycopy(marca, p, marca, p + 1, resto)
                }
                outT[p] = t
                outK[p] = cK[c]
                outV[p] = 1
                outD[p] = 0
                marca[p] = true
                n++
                anadidas++
            }
        }
        cuenta[0] = reforzadas
        cuenta[1] = anadidas
        return n
    }

    fun empacarVotos(votos: ByteArray, cantidad: Int): ByteArray {
        var todosUno = true
        for (i in 0 until cantidad) if (votos[i].toInt() != 1) { todosUno = false; break }
        if (todosUno) return ByteArray(0)
        val out = ByteArray((cantidad + 1) / 2)
        for (i in 0 until cantidad) {
            val v = votos[i].toInt().coerceIn(0, MAX_VOTOS)
            out[i shr 1] = (out[i shr 1].toInt() or (if ((i and 1) == 0) v else v shl 4)).toByte()
        }
        return out
    }

    fun desempacarVotos(empacados: ByteArray, cantidad: Int, salida: ByteArray) {
        if (empacados.size < (cantidad + 1) / 2) {
            for (i in 0 until cantidad) salida[i] = 1
            return
        }
        for (i in 0 until cantidad) {
            val b = empacados[i shr 1].toInt()
            salida[i] = (if ((i and 1) == 0) b and 15 else (b shr 4) and 15).toByte()
        }
    }

    fun fusionar(
        gT: IntArray,
        gK: ByteArray,
        gV: ByteArray,
        gN: Int,
        nT: IntArray,
        nK: ByteArray,
        nN: Int,
        mascaraG: ByteArray,
        mascaraN: ByteArray,
        duracionMs: Int,
        confianza: Float,
        maxNotas: Int,
        outT: IntArray,
        outK: ByteArray,
        outV: ByteArray,
        outMascara: ByteArray,
    ): Int {
        if (MotorNativo.fusionActiva) {
            try {
                val r = MotorNativo.nFusionar(
                    gT, gK, gV, gN, nT, nK, nN, mascaraG, mascaraN,
                    duracionMs, confianza, maxNotas, outT, outK, outV, outMascara,
                )
                if (r != MotorNativo.ERROR_NATIVO) return r
            } catch (e: Throwable) {
                MotorNativo.descartar()
            }
        }
        return fusionarReferencia(
            gT, gK, gV, gN, nT, nK, nN, mascaraG, mascaraN,
            duracionMs, confianza, maxNotas, outT, outK, outV, outMascara,
        )
    }

    fun fusionarReferencia(
        gT: IntArray,
        gK: ByteArray,
        gV: ByteArray,
        gN: Int,
        nT: IntArray,
        nK: ByteArray,
        nN: Int,
        mascaraG: ByteArray,
        mascaraN: ByteArray,
        duracionMs: Int,
        confianza: Float,
        maxNotas: Int,
        outT: IntArray,
        outK: ByteArray,
        outV: ByteArray,
        outMascara: ByteArray,
    ): Int {
        if (confianza < CONFIANZA_MINIMA) return RECHAZO_CONFIANZA
        val buckets = (duracionMs + 999) / 1000
        val ventanas = (buckets + BUCKETS_POR_VENTANA - 1) / BUCKETS_POR_VENTANA
        val malaVentana = BooleanArray(ventanas + 1)
        val solapados = IntArray(ventanas + 1)
        val viejasEn = IntArray(ventanas + 1)
        val nuevasEn = IntArray(ventanas + 1)
        for (b in 0 until buckets) if (bit(mascaraG, b) && bit(mascaraN, b)) solapados[b / BUCKETS_POR_VENTANA]++
        for (i in 0 until gN) {
            val b = gT[i] / 1000
            if (b < buckets && bit(mascaraG, b) && bit(mascaraN, b)) viejasEn[b / BUCKETS_POR_VENTANA]++
        }
        for (j in 0 until nN) {
            val b = nT[j] / 1000
            if (b < buckets && bit(mascaraG, b) && bit(mascaraN, b)) nuevasEn[b / BUCKETS_POR_VENTANA]++
        }
        for (w in 0 until ventanas) {
            if (solapados[w] < MIN_BUCKETS_SOLAPADOS) continue
            val dif = Math.abs(nuevasEn[w] - viejasEn[w])
            if (dif > maxOf(viejasEn[w] / 2, 2)) malaVentana[w] = true
        }

        val casada = IntArray(gN) { -1 }
        val usada = BooleanArray(nN)
        val oida = BooleanArray(gN)
        var oidas = 0
        var casadas = 0
        for (i in 0 until gN) {
            val b = gT[i] / 1000
            if (b >= buckets || !bit(mascaraN, b)) continue
            if (bit(mascaraG, b) && malaVentana[b / BUCKETS_POR_VENTANA]) continue
            oida[i] = true
            oidas++
            var j = primeroDesde(nT, nN, gT[i] - MARGEN_MS)
            var mejor = -1
            var mejorD = Int.MAX_VALUE
            while (j < nN && nT[j] <= gT[i] + MARGEN_MS) {
                if (!usada[j] && nK[j] == gK[i]) {
                    val d = Math.abs(nT[j] - gT[i])
                    if (d < mejorD) {
                        mejorD = d
                        mejor = j
                    }
                }
                j++
            }
            if (mejor >= 0) {
                usada[mejor] = true
                casada[i] = mejor
                casadas++
            }
        }
        if (oidas >= MIN_NOTAS_PARA_TASA && casadas < TASA_MINIMA * oidas) return RECHAZO_ALINEACION

        val tv = IntArray(gN)
        val kv = ByteArray(gN)
        val vv = ByteArray(gN)
        var m = 0
        for (i in 0 until gN) {
            val v0 = gV[i].toInt()
            if (!oida[i]) {
                tv[m] = gT[i]; kv[m] = gK[i]; vv[m] = v0.toByte(); m++
            } else if (casada[i] >= 0) {
                val p = maxOf(v0, 1)
                val t = Math.round((gT[i].toLong() * p + nT[casada[i]]).toDouble() / (p + 1)).toInt()
                tv[m] = t; kv[m] = gK[i]; vv[m] = minOf(MAX_VOTOS, v0 + 1).toByte(); m++
            } else if (v0 > 1) {
                tv[m] = gT[i]; kv[m] = gK[i]; vv[m] = v0.toByte(); m++
            }
        }
        for (i in 1 until m) {
            val t = tv[i]
            val k = kv[i]
            val v = vv[i]
            var j = i - 1
            while (j >= 0 && tv[j] > t) {
                tv[j + 1] = tv[j]; kv[j + 1] = kv[j]; vv[j + 1] = vv[j]
                j--
            }
            tv[j + 1] = t; kv[j + 1] = k; vv[j + 1] = v
        }

        var a = 0
        var j = 0
        var jListo = false
        var n = 0
        while (n < maxNotas && n < outT.size) {
            if (!jListo) {
                while (j < nN && !aceptaNueva(j, usada, nT, nK, mascaraG, mascaraN, buckets, malaVentana, gT, gK, gN, oida)) j++
                jListo = true
            }
            val hayA = a < m
            val hayN = j < nN
            if (!hayA && !hayN) break
            if (hayA && (!hayN || tv[a] <= nT[j])) {
                outT[n] = tv[a]; outK[n] = kv[a]; outV[n] = vv[a]
                a++
            } else {
                outT[n] = nT[j]; outK[n] = nK[j]; outV[n] = 1
                j++
                jListo = false
            }
            n++
        }
        unirMascaras(mascaraG, mascaraN, outMascara)
        return n
    }

    fun fusionarDuraciones(
        gT: IntArray,
        gK: ByteArray,
        gV: ByteArray,
        gD: ByteArray?,
        gN: Int,
        nT: IntArray,
        nK: ByteArray,
        nD: ByteArray?,
        nN: Int,
        oT: IntArray,
        oK: ByteArray,
        oV: ByteArray,
        oN: Int,
        outD: ByteArray,
    ) {
        for (i in 0 until oN) {
            outD[i] = 0
            val g = cercana(gT, gK, gN, oT[i], oK[i])
            if (g >= 0) {
                val viejo = if (gD == null) 0 else gD[g].toInt() and 0xFF
                val casada = oT[i] != gT[g] || oV[i] > gV[g]
                val j = if (casada) cercana(nT, nK, nN, gT[g], oK[i]) else -1
                if (j >= 0 && nD != null) {
                    val nuevo = nD[j].toInt() and 0xFF
                    outD[i] = if (gD == null) nuevo.toByte() else {
                        val p = maxOf(gV[g].toInt(), 1)
                        ((viejo.toLong() * p + nuevo + (p + 1) / 2) / (p + 1)).toInt().toByte()
                    }
                } else {
                    outD[i] = viejo.toByte()
                }
            } else {
                val j = cercana(nT, nK, nN, oT[i], oK[i])
                if (j >= 0 && nD != null && nT[j] == oT[i]) outD[i] = nD[j]
            }
        }
    }

    private fun cercana(t: IntArray, k: ByteArray, n: Int, ms: Int, tecla: Byte): Int {
        var j = primeroDesde(t, n, ms - MARGEN_MS)
        var mejor = -1
        var mejorD = Int.MAX_VALUE
        while (j < n && t[j] <= ms + MARGEN_MS) {
            if (k[j] == tecla) {
                val d = Math.abs(t[j] - ms)
                if (d < mejorD) {
                    mejorD = d
                    mejor = j
                }
            }
            j++
        }
        return mejor
    }

    private fun aceptaNueva(
        j: Int,
        usada: BooleanArray,
        nT: IntArray,
        nK: ByteArray,
        mascaraG: ByteArray,
        mascaraN: ByteArray,
        buckets: Int,
        malaVentana: BooleanArray,
        gT: IntArray,
        gK: ByteArray,
        gN: Int,
        oida: BooleanArray,
    ): Boolean {
        if (usada[j]) return false
        val b = nT[j] / 1000
        if (b < buckets && bit(mascaraG, b) && bit(mascaraN, b) && malaVentana[b / BUCKETS_POR_VENTANA]) return false
        var i = primeroDesde(gT, gN, nT[j] - DEDUPE_MS)
        while (i < gN && gT[i] <= nT[j] + DEDUPE_MS) {
            if (gK[i] == nK[j] && !oida[i]) return false
            i++
        }
        return true
    }

    private fun primeroDesde(t: IntArray, n: Int, ms: Int): Int {
        var lo = 0
        var hi = n
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (t[mid] < ms) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun refinarRitmo(
        periodoG: Double,
        faseG: Double,
        confianzaG: Int,
        escuchas: Int,
        periodoN: Double,
        faseN: Double,
        confianzaN: Int,
        desfaseMs: Int,
        salida: DoubleArray,
    ): Int {
        if (MotorNativo.ritmoActivo) {
            try {
                val r = MotorNativo.nRefinarRitmo(periodoG, faseG, confianzaG, escuchas, periodoN, faseN, confianzaN, desfaseMs, salida)
                if (r != MotorNativo.ERROR_NATIVO) return r
            } catch (e: Throwable) {
                MotorNativo.descartar()
            }
        }
        return refinarRitmoReferencia(periodoG, faseG, confianzaG, escuchas, periodoN, faseN, confianzaN, desfaseMs, salida)
    }

    fun refinarRitmoReferencia(
        periodoG: Double,
        faseG: Double,
        confianzaG: Int,
        escuchas: Int,
        periodoN: Double,
        faseN: Double,
        confianzaN: Int,
        desfaseMs: Int,
        salida: DoubleArray,
    ): Int {
        var fn = (faseN - desfaseMs) % periodoN
        if (fn < 0.0) fn += periodoN
        if (!(periodoG > 0.0)) {
            salida[0] = periodoN; salida[1] = fn; salida[2] = confianzaN.toDouble()
            return RITMO_REEMPLAZADO
        }
        val mismoTempo = Math.abs(periodoN - periodoG) <= TOLERANCIA_DE_PERIODO * periodoG
        var d = (fn - faseG) % periodoG
        if (d > periodoG / 2.0) d -= periodoG
        if (d < -periodoG / 2.0) d += periodoG
        if (mismoTempo && Math.abs(d) <= TOLERANCIA_DE_FASE * periodoG) {
            val wg = (confianzaG / 100.0 + 0.01) * minOf(maxOf(escuchas, 1), MAX_ESCUCHAS_DE_PESO)
            val wn = confianzaN / 100.0 + 0.01
            val p = (periodoG * wg + periodoN * wn) / (wg + wn)
            var f = (faseG + d * wn / (wg + wn)) % p
            if (f < 0.0) f += p
            salida[0] = p; salida[1] = f; salida[2] = maxOf(confianzaG, confianzaN).toDouble()
            return RITMO_FUSIONADO
        }
        if (confianzaN >= confianzaG + SALTO_DE_CONFIANZA_PARA_REEMPLAZAR && escuchas <= 2) {
            salida[0] = periodoN; salida[1] = fn; salida[2] = confianzaN.toDouble()
            return RITMO_REEMPLAZADO
        }
        salida[0] = periodoG; salida[1] = faseG; salida[2] = confianzaG.toDouble()
        return RITMO_IGUAL
    }
}
