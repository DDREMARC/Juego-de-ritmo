// Mismo detector de golpes, en C++. Misma prueba que en Kotlin: bombo falso a 174 BPM.
#include <chrono>
#include <cmath>
#include <cstdio>
#include <vector>
using namespace std;

struct Banda { double desde, hasta, peso; };

class DetectorDeGolpes {
public:
    explicit DetectorDeGolpes(int tasaHz) : tasa(tasaHz) {}

    bool procesar(const int* muestras, int cuantas, double hora) {
        int n = 1;
        while (n * 2 <= cuantas) n *= 2;
        if (n < 8) return false;
        preparar(n);
        for (int i = 0; i < n; i++) { re[i] = muestras[i] * ventana[i] / 128.0; im[i] = 0; }
        fft(n);
        double suma = 0;
        for (int k = 0; k < 3; k++) {
            double ahora = valorDeBanda(bandas[k], n);
            double subida = ahora - anterior[k];
            if (subida > 0) suma += bandas[k].peso * subida; // solo sube
            anterior[k] = ahora;
        }
        bool golpe = suma > 0.05 && suma > promedio() + 1.5 * desviacion() && hora - ultimoGolpe >= 200.0;
        if (golpe) ultimoGolpe = hora;
        recordar(hora, suma);
        return golpe;
    }

private:
    int tasa;
    Banda bandas[3] = {{40, 150, 1.5}, {150, 2000, 1.0}, {2000, 10000, 0.5}};
    double anterior[3] = {0, 0, 0};
    static constexpr int CAP = 512;
    double horas[CAP], subidas[CAP];
    int primero = 0, cantidad = 0;
    double ultimoGolpe = -1e18;
    int tamano = 0;
    vector<double> ventana, coseno, seno, re, im;

    void preparar(int n) {
        if (n == tamano) return;
        tamano = n;
        ventana.resize(n); coseno.resize(n / 2); seno.resize(n / 2); re.resize(n); im.resize(n);
        for (int i = 0; i < n; i++) ventana[i] = 0.5 - 0.5 * cos(2 * M_PI * i / (n - 1));
        for (int i = 0; i < n / 2; i++) { coseno[i] = cos(2 * M_PI * i / n); seno[i] = -sin(2 * M_PI * i / n); }
    }
    double valorDeBanda(const Banda& b, int n) {
        int p = max(1, (int)ceil(b.desde * n / tasa));
        int u = min(n / 2 - 1, (int)floor(b.hasta * n / tasa));
        if (u < p) return 0;
        double s = 0;
        for (int i = p; i <= u; i++) s += sqrt(re[i] * re[i] + im[i] * im[i]);
        return log(1.0 + 10.0 * (s / (u - p + 1) * 4.0 / n));
    }
    void recordar(double hora, double v) {
        while (cantidad > 0 && hora - horas[primero] > 1000.0) { primero = (primero + 1) % CAP; cantidad--; }
        if (cantidad == CAP) { primero = (primero + 1) % CAP; cantidad--; }
        int l = (primero + cantidad) % CAP;
        horas[l] = hora; subidas[l] = v; cantidad++;
    }
    double promedio() {
        if (!cantidad) return 0;
        double s = 0;
        for (int i = 0; i < cantidad; i++) s += subidas[(primero + i) % CAP];
        return s / cantidad;
    }
    double desviacion() {
        if (!cantidad) return 0;
        double m = promedio(), s = 0;
        for (int i = 0; i < cantidad; i++) { double d = subidas[(primero + i) % CAP] - m; s += d * d; }
        return sqrt(s / cantidad);
    }
    void fft(int n) {
        int j = 0;
        for (int i = 1; i < n; i++) {
            int bit = n >> 1;
            while (j & bit) { j ^= bit; bit >>= 1; }
            j ^= bit;
            if (i < j) { swap(re[i], re[j]); swap(im[i], im[j]); }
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
};

static const int TASA = 44100;

static vector<double> musicaFalsa(int bpm, int segundos) {
    vector<double> o((size_t)TASA * segundos, 0.0);
    double porGolpe = TASA * 60.0 / bpm;
    int ruido = 12345;
    for (int g = 0;; g++) {
        int ini = (int)(g * porGolpe);
        if (ini >= (int)o.size()) break;
        for (int i = 0; i < 4000 && ini + i < (int)o.size(); i++) {
            double t = i / (double)TASA;
            double v = 0.7 * sin(2 * M_PI * 60 * t) * exp(-t / 0.05);
            if (i < 200) {
                ruido = (int)((unsigned)ruido * 1103515245u + 12345u);
                v += 0.3 * (((ruido >> 16) & 0x7FFF) / 16384.0 - 1.0) * (1 - i / 200.0);
            }
            o[ini + i] += v;
        }
    }
    return o;
}

int main() {
    const int bpm = 174, segundos = 12, vueltas = 200;
    auto audio = musicaFalsa(bpm, segundos);
    int golpes = 0;
    long cuadros = 0;
    auto t0 = chrono::steady_clock::now();
    for (int v = 0; v < vueltas; v++) {
        DetectorDeGolpes d(TASA);
        int ventana[1024];
        golpes = 0;
        for (double hora = 1024.0 / TASA * 1000; hora < audio.size() * 1000.0 / TASA; hora += 1000.0 / 60) {
            int fin = (int)(hora * TASA / 1000);
            for (int i = 0; i < 1024; i++) {
                int x = (int)lround(audio[fin - 1024 + i] * 127);
                ventana[i] = x < -128 ? -128 : x > 127 ? 127 : x;
            }
            if (d.procesar(ventana, 1024, hora)) golpes++;
            cuadros++;
        }
    }
    double us = chrono::duration<double, micro>(chrono::steady_clock::now() - t0).count();
    printf("C++    golpes=%d (esperados ~%d)  %.1f us por cuadro\n", golpes, (int)(segundos * bpm / 60.0), us / cuadros);
}
