pub const MARGEN_MS: i32 = 70;
pub const MAX_VOTOS: i32 = 15;
pub const CONFIANZA_MINIMA: f32 = 0.6;
pub const BUCKETS_POR_VENTANA: i32 = 10;
pub const MIN_BUCKETS_SOLAPADOS: i32 = 4;
pub const MIN_NOTAS_PARA_TASA: i32 = 8;
pub const TASA_MINIMA: f32 = 0.35;
pub const DEDUPE_MS: i32 = 60;
pub const RECHAZO_CONFIANZA: i32 = -1;
pub const RECHAZO_ALINEACION: i32 = -2;
pub const ERROR_ENTRADA: i32 = -100;

pub const RITMO_IGUAL: i32 = 0;
pub const RITMO_FUSIONADO: i32 = 1;
pub const RITMO_REEMPLAZADO: i32 = 2;
pub const TOLERANCIA_DE_PERIODO: f64 = 0.02;
pub const TOLERANCIA_DE_FASE: f64 = 0.12;
pub const SALTO_DE_CONFIANZA_PARA_REEMPLAZAR: i32 = 20;
pub const MAX_ESCUCHAS_DE_PESO: i32 = 8;

fn bit(m: &[u8], b: i32) -> bool {
    b >= 0 && ((b >> 3) as usize) < m.len() && (m[(b >> 3) as usize] & (1u8 << (b & 7))) != 0
}

pub struct Entrada<'a> {
    pub g_t: &'a [i32],
    pub g_k: &'a [u8],
    pub g_v: &'a [u8],
    pub g_n: usize,
    pub n_t: &'a [i32],
    pub n_k: &'a [u8],
    pub n_n: usize,
    pub mascara_g: &'a [u8],
    pub mascara_n: &'a [u8],
    pub duracion_ms: i32,
    pub confianza: f32,
    pub max_notas: i32,
    pub tope_salida: usize,
    pub largo_mascara: usize,
}

pub struct Salida {
    pub t: Vec<i32>,
    pub k: Vec<u8>,
    pub v: Vec<u8>,
    pub mascara: Vec<u8>,
}

pub fn unir_mascaras(a: &[u8], b: &[u8], largo: usize) -> Vec<u8> {
    (0..largo)
        .map(|i| a.get(i).copied().unwrap_or(0) | b.get(i).copied().unwrap_or(0))
        .collect()
}

fn primero_desde(t: &[i32], n: usize, ms: i32) -> usize {
    let mut lo = 0usize;
    let mut hi = n;
    while lo < hi {
        let mid = (lo + hi) >> 1;
        if t[mid] < ms {
            lo = mid + 1;
        } else {
            hi = mid;
        }
    }
    lo
}

pub fn fusionar(e: &Entrada<'_>) -> Result<Salida, i32> {
    if e.g_t.len() < e.g_n
        || e.g_k.len() < e.g_n
        || e.g_v.len() < e.g_n
        || e.n_t.len() < e.n_n
        || e.n_k.len() < e.n_n
    {
        return Err(ERROR_ENTRADA);
    }
    if e.confianza < CONFIANZA_MINIMA {
        return Err(RECHAZO_CONFIANZA);
    }
    let (g_t, g_k, n_t, n_k) = (e.g_t, e.g_k, e.n_t, e.n_k);
    let (g_n, n_n) = (e.g_n, e.n_n);
    let (mascara_g, mascara_n) = (e.mascara_g, e.mascara_n);
    let buckets = e.duracion_ms.wrapping_add(999) / 1000;
    let ventanas = buckets.wrapping_add(BUCKETS_POR_VENTANA - 1) / BUCKETS_POR_VENTANA;
    if ventanas.wrapping_add(1) < 0 {
        return Err(ERROR_ENTRADA);
    }
    let nv = (ventanas + 1) as usize;
    let mut mala_ventana = vec![false; nv];
    let mut solapados = vec![0i32; nv];
    let mut viejas_en = vec![0i32; nv];
    let mut nuevas_en = vec![0i32; nv];
    for b in 0..buckets.max(0) {
        if bit(mascara_g, b) && bit(mascara_n, b) {
            solapados[(b / BUCKETS_POR_VENTANA) as usize] += 1;
        }
    }
    for i in 0..g_n {
        let b = g_t[i] / 1000;
        if b < buckets && bit(mascara_g, b) && bit(mascara_n, b) {
            viejas_en[(b / BUCKETS_POR_VENTANA) as usize] += 1;
        }
    }
    for j in 0..n_n {
        let b = n_t[j] / 1000;
        if b < buckets && bit(mascara_g, b) && bit(mascara_n, b) {
            nuevas_en[(b / BUCKETS_POR_VENTANA) as usize] += 1;
        }
    }
    for w in 0..ventanas.max(0) as usize {
        if solapados[w] < MIN_BUCKETS_SOLAPADOS {
            continue;
        }
        let dif = (nuevas_en[w] - viejas_en[w]).abs();
        if dif > (viejas_en[w] / 2).max(2) {
            mala_ventana[w] = true;
        }
    }

    let mut casada = vec![-1i32; g_n];
    let mut usada = vec![false; n_n];
    let mut oida = vec![false; g_n];
    let mut oidas = 0i32;
    let mut casadas = 0i32;
    for i in 0..g_n {
        let b = g_t[i] / 1000;
        if b >= buckets || !bit(mascara_n, b) {
            continue;
        }
        if bit(mascara_g, b) && mala_ventana[(b / BUCKETS_POR_VENTANA) as usize] {
            continue;
        }
        oida[i] = true;
        oidas += 1;
        let mut j = primero_desde(n_t, n_n, g_t[i].wrapping_sub(MARGEN_MS));
        let mut mejor: i32 = -1;
        let mut mejor_d = i32::MAX;
        while j < n_n && n_t[j] <= g_t[i].wrapping_add(MARGEN_MS) {
            if !usada[j] && n_k[j] == g_k[i] {
                let d = n_t[j].wrapping_sub(g_t[i]).wrapping_abs();
                if d < mejor_d {
                    mejor_d = d;
                    mejor = j as i32;
                }
            }
            j += 1;
        }
        if mejor >= 0 {
            usada[mejor as usize] = true;
            casada[i] = mejor;
            casadas += 1;
        }
    }
    if oidas >= MIN_NOTAS_PARA_TASA && (casadas as f32) < TASA_MINIMA * oidas as f32 {
        return Err(RECHAZO_ALINEACION);
    }

    let mut viejas: Vec<(i32, u8, i8)> = Vec::with_capacity(g_n);
    for i in 0..g_n {
        let v0 = e.g_v[i] as i8 as i32;
        if !oida[i] {
            viejas.push((g_t[i], g_k[i], v0 as i8));
        } else if casada[i] >= 0 {
            let p = v0.max(1);
            let x = (g_t[i] as i64 * p as i64 + n_t[casada[i] as usize] as i64) as f64 / (p + 1) as f64;
            let t = (x + 0.5).floor() as i64 as i32;
            viejas.push((t, g_k[i], MAX_VOTOS.min(v0 + 1) as i8));
        } else if v0 > 1 {
            viejas.push((g_t[i], g_k[i], v0 as i8));
        }
    }
    viejas.sort_by_key(|x| x.0);
    let m = viejas.len();

    let max = e.tope_salida;
    let mut salida = Salida { t: Vec::new(), k: Vec::new(), v: Vec::new(), mascara: Vec::new() };
    let mut a = 0usize;
    let mut j = 0usize;
    let mut n = 0usize;
    let mut j_listo = false;
    while (n as i64) < e.max_notas as i64 && n < max {
        if !j_listo {
            while j < n_n
                && !acepta_nueva(
                    j, &usada, n_t, n_k, mascara_g, mascara_n, buckets, &mala_ventana, g_t, g_k, g_n, &oida,
                )
            {
                j += 1;
            }
            j_listo = true;
        }
        let hay_a = a < m;
        let hay_n = j < n_n;
        if !hay_a && !hay_n {
            break;
        }
        if hay_a && (!hay_n || viejas[a].0 <= n_t[j]) {
            salida.t.push(viejas[a].0);
            salida.k.push(viejas[a].1);
            salida.v.push(viejas[a].2 as u8);
            a += 1;
        } else {
            salida.t.push(n_t[j]);
            salida.k.push(n_k[j]);
            salida.v.push(1);
            j += 1;
            j_listo = false;
        }
        n += 1;
    }
    salida.mascara = unir_mascaras(mascara_g, mascara_n, e.largo_mascara);
    Ok(salida)
}

#[allow(clippy::too_many_arguments)]
fn acepta_nueva(
    j: usize,
    usada: &[bool],
    n_t: &[i32],
    n_k: &[u8],
    mascara_g: &[u8],
    mascara_n: &[u8],
    buckets: i32,
    mala_ventana: &[bool],
    g_t: &[i32],
    g_k: &[u8],
    g_n: usize,
    oida: &[bool],
) -> bool {
    if usada[j] {
        return false;
    }
    let b = n_t[j] / 1000;
    if b < buckets && bit(mascara_g, b) && bit(mascara_n, b) && mala_ventana[(b / BUCKETS_POR_VENTANA) as usize] {
        return false;
    }
    let mut i = primero_desde(g_t, g_n, n_t[j].wrapping_sub(DEDUPE_MS));
    while i < g_n && g_t[i] <= n_t[j].wrapping_add(DEDUPE_MS) {
        if g_k[i] == n_k[j] && !oida[i] {
            return false;
        }
        i += 1;
    }
    true
}

pub fn refinar_ritmo(
    periodo_g: f64,
    fase_g: f64,
    confianza_g: i32,
    escuchas: i32,
    periodo_n: f64,
    fase_n: f64,
    confianza_n: i32,
    desfase_ms: i32,
    salida: &mut [f64; 3],
) -> i32 {
    let mut fn_ = (fase_n - desfase_ms as f64) % periodo_n;
    if fn_ < 0.0 {
        fn_ += periodo_n;
    }
    if !(periodo_g > 0.0) {
        *salida = [periodo_n, fn_, confianza_n as f64];
        return RITMO_REEMPLAZADO;
    }
    let mismo_tempo = (periodo_n - periodo_g).abs() <= TOLERANCIA_DE_PERIODO * periodo_g;
    let mut d = (fn_ - fase_g) % periodo_g;
    if d > periodo_g / 2.0 {
        d -= periodo_g;
    }
    if d < -periodo_g / 2.0 {
        d += periodo_g;
    }
    if mismo_tempo && d.abs() <= TOLERANCIA_DE_FASE * periodo_g {
        let wg = (confianza_g as f64 / 100.0 + 0.01) * (escuchas.max(1).min(MAX_ESCUCHAS_DE_PESO)) as f64;
        let wn = confianza_n as f64 / 100.0 + 0.01;
        let p = (periodo_g * wg + periodo_n * wn) / (wg + wn);
        let mut f = (fase_g + d * wn / (wg + wn)) % p;
        if f < 0.0 {
            f += p;
        }
        *salida = [p, f, confianza_g.max(confianza_n) as f64];
        return RITMO_FUSIONADO;
    }
    if confianza_n >= confianza_g.wrapping_add(SALTO_DE_CONFIANZA_PARA_REEMPLAZAR) && escuchas <= 2 {
        *salida = [periodo_n, fn_, confianza_n as f64];
        return RITMO_REEMPLAZADO;
    }
    *salida = [periodo_g, fase_g, confianza_g as f64];
    RITMO_IGUAL
}
