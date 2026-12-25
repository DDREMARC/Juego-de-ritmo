// Mismo detector de golpes, en Rust. Misma prueba que en Kotlin: bombo falso a 174 BPM.
use std::f64::consts::PI;
use std::time::Instant;

struct Banda { desde: f64, hasta: f64, peso: f64 }

struct DetectorDeGolpes {
    tasa: f64,
    bandas: [Banda; 3],
    anterior: [f64; 3],
    horas: Vec<f64>,
    subidas: Vec<f64>,
    primero: usize,
    cantidad: usize,
    ultimo_golpe: f64,
    ventana: Vec<f64>, coseno: Vec<f64>, seno: Vec<f64>, re: Vec<f64>, im: Vec<f64>,
}

const CAP: usize = 512;

impl DetectorDeGolpes {
    fn nuevo(tasa: i32) -> Self {
        DetectorDeGolpes {
            tasa: tasa as f64,
            bandas: [
                Banda { desde: 40.0, hasta: 150.0, peso: 1.5 },
                Banda { desde: 150.0, hasta: 2000.0, peso: 1.0 },
                Banda { desde: 2000.0, hasta: 10000.0, peso: 0.5 },
            ],
            anterior: [0.0; 3],
            horas: vec![0.0; CAP], subidas: vec![0.0; CAP],
            primero: 0, cantidad: 0, ultimo_golpe: f64::NEG_INFINITY,
            ventana: vec![], coseno: vec![], seno: vec![], re: vec![], im: vec![],
        }
    }

    fn procesar(&mut self, muestras: &[i32], hora: f64) -> bool {
        let mut n = 1;
        while n * 2 <= muestras.len() { n *= 2; }
        if n < 8 { return false; }
        if self.ventana.len() != n { self.preparar(n); }
        for i in 0..n {
            self.re[i] = muestras[i] as f64 * self.ventana[i] / 128.0;
            self.im[i] = 0.0;
        }
        self.fft(n);
        let mut suma = 0.0;
        for k in 0..3 {
            let ahora = self.valor_de_banda(k, n);
            let subida = ahora - self.anterior[k];
            if subida > 0.0 { suma += self.bandas[k].peso * subida; } // solo sube
            self.anterior[k] = ahora;
        }
        let golpe = suma > 0.05
            && suma > self.promedio() + 1.5 * self.desviacion()
            && hora - self.ultimo_golpe >= 200.0;
        if golpe { self.ultimo_golpe = hora; }
        self.recordar(hora, suma);
        golpe
    }

    fn preparar(&mut self, n: usize) {
        self.ventana = (0..n).map(|i| 0.5 - 0.5 * (2.0 * PI * i as f64 / (n - 1) as f64).cos()).collect();
        self.coseno = (0..n / 2).map(|i| (2.0 * PI * i as f64 / n as f64).cos()).collect();
        self.seno = (0..n / 2).map(|i| -(2.0 * PI * i as f64 / n as f64).sin()).collect();
        self.re = vec![0.0; n];
        self.im = vec![0.0; n];
    }

    fn valor_de_banda(&self, k: usize, n: usize) -> f64 {
        let b = &self.bandas[k];
        let p = ((b.desde * n as f64 / self.tasa).ceil() as usize).max(1);
        let u = ((b.hasta * n as f64 / self.tasa).floor() as usize).min(n / 2 - 1);
        if u < p { return 0.0; }
        let mut s = 0.0;
        for i in p..=u { s += (self.re[i] * self.re[i] + self.im[i] * self.im[i]).sqrt(); }
        (1.0 + 10.0 * (s / (u - p + 1) as f64 * 4.0 / n as f64)).ln()
    }

    fn recordar(&mut self, hora: f64, v: f64) {
        while self.cantidad > 0 && hora - self.horas[self.primero] > 1000.0 {
            self.primero = (self.primero + 1) % CAP; self.cantidad -= 1;
        }
        if self.cantidad == CAP { self.primero = (self.primero + 1) % CAP; self.cantidad -= 1; }
        let l = (self.primero + self.cantidad) % CAP;
        self.horas[l] = hora; self.subidas[l] = v; self.cantidad += 1;
    }

    fn promedio(&self) -> f64 {
        if self.cantidad == 0 { return 0.0; }
        (0..self.cantidad).map(|i| self.subidas[(self.primero + i) % CAP]).sum::<f64>() / self.cantidad as f64
    }

    fn desviacion(&self) -> f64 {
        if self.cantidad == 0 { return 0.0; }
        let m = self.promedio();
        let s: f64 = (0..self.cantidad).map(|i| { let d = self.subidas[(self.primero + i) % CAP] - m; d * d }).sum();
        (s / self.cantidad as f64).sqrt()
    }

    fn fft(&mut self, n: usize) {
        let mut j = 0;
        for i in 1..n {
            let mut bit = n >> 1;
            while j & bit != 0 { j ^= bit; bit >>= 1; }
            j ^= bit;
            if i < j { self.re.swap(i, j); self.im.swap(i, j); }
        }
        let mut largo = 2;
        while largo <= n {
            let salto = n / largo;
            let mut ini = 0;
            while ini < n {
                for k in 0..largo / 2 {
                    let (c, s) = (self.coseno[k * salto], self.seno[k * salto]);
                    let (a, b) = (ini + k, ini + k + largo / 2);
                    let tr = self.re[b] * c - self.im[b] * s;
                    let ti = self.re[b] * s + self.im[b] * c;
                    self.re[b] = self.re[a] - tr; self.im[b] = self.im[a] - ti;
                    self.re[a] += tr; self.im[a] += ti;
                }
                ini += largo;
            }
            largo <<= 1;
        }
    }
}

const TASA: i32 = 44100;

fn musica_falsa(bpm: i32, segundos: i32) -> Vec<f64> {
    let mut o = vec![0.0; (TASA * segundos) as usize];
    let por_golpe = TASA as f64 * 60.0 / bpm as f64;
    let mut ruido: i32 = 12345;
    let mut g = 0;
    loop {
        let ini = (g as f64 * por_golpe) as usize;
        if ini >= o.len() { break; }
        for i in 0..4000usize {
            if ini + i >= o.len() { break; }
            let t = i as f64 / TASA as f64;
            let mut v = 0.7 * (2.0 * PI * 60.0 * t).sin() * (-t / 0.05).exp();
            if i < 200 {
                ruido = ruido.wrapping_mul(1103515245).wrapping_add(12345);
                v += 0.3 * (((ruido >> 16) & 0x7FFF) as f64 / 16384.0 - 1.0) * (1.0 - i as f64 / 200.0);
            }
            o[ini + i] += v;
        }
        g += 1;
    }
    o
}

fn main() {
    let (bpm, segundos, vueltas) = (174, 12, 200);
    let audio = musica_falsa(bpm, segundos);
    let mut golpes = 0;
    let mut cuadros: u64 = 0;
    let t0 = Instant::now();
    for _ in 0..vueltas {
        let mut d = DetectorDeGolpes::nuevo(TASA);
        let mut ventana = [0i32; 1024];
        golpes = 0;
        let mut hora = 1024.0 / TASA as f64 * 1000.0;
        while hora < audio.len() as f64 * 1000.0 / TASA as f64 {
            let fin = (hora * TASA as f64 / 1000.0) as usize;
            for i in 0..1024 {
                let x = (audio[fin - 1024 + i] * 127.0).round() as i32;
                ventana[i] = x.clamp(-128, 127);
            }
            if d.procesar(&ventana, hora) { golpes += 1; }
            cuadros += 1;
            hora += 1000.0 / 60.0;
        }
    }
    let us = t0.elapsed().as_secs_f64() * 1e6;
    println!("Rust   golpes={} (esperados ~{})  {:.1} us por cuadro", golpes, segundos * bpm / 60, us / cuadros as f64);
}
