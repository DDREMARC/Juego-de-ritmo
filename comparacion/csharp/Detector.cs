// Mismo detector de golpes, en C#. Misma prueba que en Kotlin: bombo falso a 174 BPM.
using System;
using System.Diagnostics;

class Banda { public double Desde, Hasta, Peso; public Banda(double d, double h, double p) { Desde = d; Hasta = h; Peso = p; } }

class DetectorDeGolpes {
    readonly int tasa;
    readonly Banda[] bandas = { new Banda(40, 150, 1.5), new Banda(150, 2000, 1.0), new Banda(2000, 10000, 0.5) };
    readonly double[] anterior = new double[3];
    const int CAP = 512;
    readonly double[] horas = new double[CAP], subidas = new double[CAP];
    int primero, cantidad;
    double ultimoGolpe = double.NegativeInfinity;
    int tamano;
    double[] ventana, coseno, seno, re, im;

    public DetectorDeGolpes(int tasaHz) { tasa = tasaHz; }

    public bool Procesar(int[] muestras, double hora) {
        int n = 1;
        while (n * 2 <= muestras.Length) n *= 2;
        if (n < 8) return false;
        Preparar(n);
        for (int i = 0; i < n; i++) { re[i] = muestras[i] * ventana[i] / 128.0; im[i] = 0; }
        Fft(n);
        double suma = 0;
        for (int k = 0; k < 3; k++) {
            double ahora = ValorDeBanda(bandas[k], n);
            double subida = ahora - anterior[k];
            if (subida > 0) suma += bandas[k].Peso * subida; // solo sube
            anterior[k] = ahora;
        }
        bool golpe = suma > 0.05 && suma > Promedio() + 1.5 * Desviacion() && hora - ultimoGolpe >= 200.0;
        if (golpe) ultimoGolpe = hora;
        Recordar(hora, suma);
        return golpe;
    }

    void Preparar(int n) {
        if (n == tamano) return;
        tamano = n;
        ventana = new double[n]; coseno = new double[n / 2]; seno = new double[n / 2]; re = new double[n]; im = new double[n];
        for (int i = 0; i < n; i++) ventana[i] = 0.5 - 0.5 * Math.Cos(2 * Math.PI * i / (n - 1));
        for (int i = 0; i < n / 2; i++) { coseno[i] = Math.Cos(2 * Math.PI * i / n); seno[i] = -Math.Sin(2 * Math.PI * i / n); }
    }

    double ValorDeBanda(Banda b, int n) {
        int p = Math.Max(1, (int)Math.Ceiling(b.Desde * n / tasa));
        int u = Math.Min(n / 2 - 1, (int)Math.Floor(b.Hasta * n / tasa));
        if (u < p) return 0;
        double s = 0;
        for (int i = p; i <= u; i++) s += Math.Sqrt(re[i] * re[i] + im[i] * im[i]);
        return Math.Log(1.0 + 10.0 * (s / (u - p + 1) * 4.0 / n));
    }

    void Recordar(double hora, double v) {
        while (cantidad > 0 && hora - horas[primero] > 1000.0) { primero = (primero + 1) % CAP; cantidad--; }
        if (cantidad == CAP) { primero = (primero + 1) % CAP; cantidad--; }
        int l = (primero + cantidad) % CAP;
        horas[l] = hora; subidas[l] = v; cantidad++;
    }

    double Promedio() {
        if (cantidad == 0) return 0;
        double s = 0;
        for (int i = 0; i < cantidad; i++) s += subidas[(primero + i) % CAP];
        return s / cantidad;
    }

    double Desviacion() {
        if (cantidad == 0) return 0;
        double m = Promedio(), s = 0;
        for (int i = 0; i < cantidad; i++) { double d = subidas[(primero + i) % CAP] - m; s += d * d; }
        return Math.Sqrt(s / cantidad);
    }

    void Fft(int n) {
        int j = 0;
        for (int i = 1; i < n; i++) {
            int bit = n >> 1;
            while ((j & bit) != 0) { j ^= bit; bit >>= 1; }
            j ^= bit;
            if (i < j) { (re[i], re[j]) = (re[j], re[i]); (im[i], im[j]) = (im[j], im[i]); }
        }
        for (int largo = 2; largo <= n; largo <<= 1) {
            int salto = n / largo;
            for (int ini = 0; ini < n; ini += largo)
                for (int k = 0; k < largo / 2; k++) {
                    double c = coseno[k * salto], s = seno[k * salto];
                    int a = ini + k, b = a + largo / 2;
                    double tr = re[b] * c - im[b] * s, ti = re[b] * s + im[b] * c;
                    re[b] = re[a] - tr; im[b] = im[a] - ti;
                    re[a] += tr; im[a] += ti;
                }
        }
    }
}

static class Programa {
    const int TASA = 44100;

    static double[] MusicaFalsa(int bpm, int segundos) {
        var o = new double[TASA * segundos];
        double porGolpe = TASA * 60.0 / bpm;
        int ruido = 12345;
        for (int g = 0; ; g++) {
            int ini = (int)(g * porGolpe);
            if (ini >= o.Length) break;
            for (int i = 0; i < 4000 && ini + i < o.Length; i++) {
                double t = i / (double)TASA;
                double v = 0.7 * Math.Sin(2 * Math.PI * 60 * t) * Math.Exp(-t / 0.05);
                if (i < 200) {
                    unchecked { ruido = ruido * 1103515245 + 12345; }
                    v += 0.3 * (((ruido >> 16) & 0x7FFF) / 16384.0 - 1.0) * (1 - i / 200.0);
                }
                o[ini + i] += v;
            }
        }
        return o;
    }

    static void Main() {
        int bpm = 174, segundos = 12, vueltas = 200;
        var audio = MusicaFalsa(bpm, segundos);
        int golpes = 0; long cuadros = 0;
        var reloj = Stopwatch.StartNew();
        for (int v = 0; v < vueltas; v++) {
            var d = new DetectorDeGolpes(TASA);
            var ventana = new int[1024];
            golpes = 0;
            for (double hora = 1024.0 / TASA * 1000; hora < audio.Length * 1000.0 / TASA; hora += 1000.0 / 60) {
                int fin = (int)(hora * TASA / 1000);
                for (int i = 0; i < 1024; i++) {
                    int x = (int)Math.Round(audio[fin - 1024 + i] * 127, MidpointRounding.AwayFromZero);
                    ventana[i] = Math.Clamp(x, -128, 127);
                }
                if (d.Procesar(ventana, hora)) golpes++;
                cuadros++;
            }
        }
        double us = reloj.Elapsed.TotalMilliseconds * 1000;
        Console.WriteLine($"C#     golpes={golpes} (esperados ~{segundos * bpm / 60})  {us / cuadros:F1} us por cuadro");
    }
}
