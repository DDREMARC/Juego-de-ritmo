use crate::codec;
#[cfg(feature = "fusion")]
use crate::fusion::{self, Entrada};
use crate::notas;
use crate::{codificar_empacado, decodificar_indexado};

const V1: &str = "01000211223344556677880003a980000000640004000300000009ff0180a01fe907aa1491d010fffffffffffffffb000003e8fffffff90000000000000000b0ce648e";
const V2: &str = "0201112233445566778880d30e0000018bcfe568000403090143fa000042f100005009546974756c6f20c3b1054175746f72ff0180a01fe907aa1491d010458f14a7";
const V3: &str = "0302112233445566778880d30e0000018bcfe56800040309030743fa000042f100005009546974756c6f20c3b1054175746f72ff0180a01fe907aa1491d01021f3fffffffffffffff7e807000000000000000000000000000000cebc7b09";

fn desde_hex(s: &str) -> Vec<u8> {
    (0..s.len()).step_by(2).map(|i| u8::from_str_radix(&s[i..i + 2], 16).unwrap()).collect()
}

fn con_crc(mut cuerpo: Vec<u8>) -> Vec<u8> {
    let c = crc32fast::hash(&cuerpo);
    cuerpo.extend_from_slice(&c.to_be_bytes());
    cuerpo
}

struct Xor(u64);

impl Xor {
    fn sig(&mut self) -> u64 {
        self.0 ^= self.0 << 13;
        self.0 ^= self.0 >> 7;
        self.0 ^= self.0 << 17;
        self.0
    }
}

#[test]
fn decodifica_v1() {
    let d = desde_hex(V1);
    let l = codec::decodificar(&d).unwrap();
    assert!(l.migrada);
    assert_eq!(l.canciones.len(), 2);
    let c = &l.canciones[0];
    assert_eq!(c.hash, 0x1122334455667788);
    assert_eq!(c.duracion, 240000);
    assert_eq!(c.ultimo, 100);
    assert_eq!(c.cantidad, 4);
    assert_eq!(c.escuchas, 1);
    assert_eq!(c.mascara, &[0xff, 0x01, 0x80]);
    assert_eq!(c.periodo, 0.0);
    let d2 = &l.canciones[1];
    assert_eq!(d2.hash, -5);
    assert_eq!(d2.ultimo, -7);
    assert_eq!(d2.escuchas, 0);
}

#[test]
fn decodifica_v2() {
    let d = desde_hex(V2);
    let l = codec::decodificar(&d).unwrap();
    assert!(!l.migrada);
    let c = &l.canciones[0];
    assert_eq!(c.ultimo, 1_700_000_000_000);
    assert_eq!(c.escuchas, 1);
    assert_eq!(c.periodo, 500.0);
    assert_eq!(c.fase, 120.5);
    assert_eq!(c.confianza, 80);
    assert_eq!(c.titulo, "Titulo \u{f1}".as_bytes());
    assert_eq!(c.artista, b"Autor");
}

#[test]
fn decodifica_v3_y_reescribe_identico() {
    let d = desde_hex(V3);
    let l = codec::decodificar(&d).unwrap();
    assert_eq!(l.canciones[0].escuchas, 7);
    assert_eq!(l.canciones[0].votos, &[0x21, 0xf3]);
    assert_eq!(l.canciones[1].hash, -9);
    assert_eq!(l.canciones[1].duracion, 1000);
    assert!(l.canciones.iter().all(|c| c.duraciones.is_empty()));
    let mut cuerpo = d[..d.len() - 4].to_vec();
    cuerpo[0] = 4;
    assert_eq!(codec::codificar(&l.canciones), con_crc(cuerpo));
}

#[test]
fn v4_con_duraciones_ida_y_vuelta_y_lectores_viejos_sin_duracion() {
    let d = desde_hex(V3);
    let l = codec::decodificar(&d).unwrap();
    let mut cs = l.canciones.clone();
    let dur = [0u8, 12, 0, 255, 3, 0, 7];
    cs[0].duraciones = &dur[..cs[0].cantidad as usize];
    let datos = codec::codificar(&cs);
    assert_eq!(datos[0], 4);
    let r = codec::decodificar(&datos).unwrap();
    assert_eq!(r.canciones[0].duraciones, &dur[..cs[0].cantidad as usize]);
    assert!(r.canciones[1].duraciones.is_empty());
    assert_eq!(codec::codificar(&r.canciones), datos);
    let p = decodificar_indexado(&datos);
    assert_eq!(codificar_empacado(&reconstruir(&datos, &p)).unwrap(), datos);
}

#[test]
fn duraciones_de_largo_distinto_a_la_cantidad_no_se_escriben() {
    let d = desde_hex(V3);
    let l = codec::decodificar(&d).unwrap();
    let mut cs = l.canciones.clone();
    let dur = [1u8; 40];
    let cant = cs[0].cantidad as usize;
    cs[0].duraciones = &dur[..cant + 1];
    let con_largo_malo = codec::codificar(&cs);
    cs[0].duraciones = &[];
    assert_eq!(con_largo_malo, codec::codificar(&cs));
    if cant > 0 {
        cs[0].duraciones = &dur[..cant - 1];
        assert_eq!(con_largo_malo, codec::codificar(&cs));
    }
    let r = codec::decodificar(&con_largo_malo).unwrap();
    assert!(r.canciones[0].duraciones.is_empty());
}

fn reconstruir(datos: &[u8], idx: &[u8]) -> Vec<u8> {
    let n = u32::from_le_bytes(idx[2..6].try_into().unwrap()) as usize;
    let mut cab = Vec::new();
    let mut blobs = Vec::new();
    cab.extend_from_slice(&(n as u32).to_le_bytes());
    for i in 0..n {
        let h = &idx[6 + i * 88..6 + (i + 1) * 88];
        cab.extend_from_slice(&h[..40]);
        for k in 0..6 {
            let off = i32::from_le_bytes(h[40 + k * 8..44 + k * 8].try_into().unwrap()) as usize;
            let len = i32::from_le_bytes(h[44 + k * 8..48 + k * 8].try_into().unwrap()) as usize;
            cab.extend_from_slice(&(len as i32).to_le_bytes());
            blobs.extend_from_slice(&datos[off..off + len]);
        }
    }
    cab.extend_from_slice(&blobs);
    cab
}

#[test]
fn empaque_ida_y_vuelta() {
    let d = desde_hex(V3);
    let p = decodificar_indexado(&d);
    assert_eq!(p[0], 0);
    assert_eq!(p[1], 0);
    let esperado = codec::codificar(&codec::decodificar(&d).unwrap().canciones);
    assert_eq!(codificar_empacado(&reconstruir(&d, &p)).unwrap(), esperado);
}

#[test]
fn cualquier_byte_cambiado_o_corte_se_rechaza() {
    for v in [V1, V2, V3] {
        let d = desde_hex(v);
        for i in 0..d.len() {
            let mut m = d.clone();
            m[i] ^= 0x5a;
            assert!(codec::decodificar(&m).is_none(), "byte {i}");
            assert_eq!(decodificar_indexado(&m), vec![1]);
            assert!(codec::decodificar(&d[..i]).is_none(), "corte {i}");
        }
    }
}

#[test]
fn estructura_mala_con_crc_correcto_se_rechaza() {
    let d = desde_hex(V3);
    let cuerpo = &d[..d.len() - 4];
    assert!(codec::decodificar(&con_crc(cuerpo.to_vec())).is_some());
    let mut extra = cuerpo.to_vec();
    extra.push(0);
    assert!(codec::decodificar(&con_crc(extra)).is_none());
    assert!(codec::decodificar(&con_crc(cuerpo[..cuerpo.len() - 1].to_vec())).is_none());
    let mut version = cuerpo.to_vec();
    version[0] = 9;
    assert!(codec::decodificar(&con_crc(version)).is_none());
    assert!(codec::decodificar(&con_crc(vec![3, 0xff, 0xff, 0xff, 0xff, 0x7f])).is_none());
    assert!(codec::decodificar(&con_crc(vec![3, 0xff, 0xff, 0xff, 0xff, 0x08])).is_none());
    assert!(codec::decodificar(&con_crc(vec![3, 0])).is_some());
}

#[test]
fn fuzz_no_entra_en_panico() {
    let mut x = Xor(0x9e3779b97f4a7c15);
    let base = desde_hex(V3);
    for i in 0..30000 {
        let mut b = if i % 2 == 0 { base[..base.len() - 4].to_vec() } else { Vec::new() };
        let largo = (x.sig() % 90) as usize;
        for _ in 0..largo {
            b.push(x.sig() as u8);
        }
        if !b.is_empty() && i % 3 == 0 {
            let p = (x.sig() as usize) % b.len();
            b[p] = x.sig() as u8;
        }
        let r = decodificar_indexado(&con_crc(b));
        assert!(r[0] == 0 || r[0] == 1);
    }
    for i in 0..5000 {
        let b: Vec<u8> = (0..(x.sig() % 200)).map(|_| x.sig() as u8).collect();
        let _ = codificar_empacado(&b);
        let _ = i;
    }
    assert!(codificar_empacado(&[]).is_none());
    assert!(codificar_empacado(&[255, 255, 255, 255]).is_none());
}

#[test]
fn notas_varint_validas_e_invalidas() {
    assert!(notas::validar(&[], 0));
    assert!(!notas::validar(&[], 1));
    assert!(notas::validar(&[0x04, 0x05], 2));
    assert!(!notas::validar(&[0x80], 1));
    assert!(notas::validar(&[0x80, 0x80, 0x80, 0x80, 0x80, 0x00], 1));
    assert!(!notas::validar(&[0x80, 0x80, 0x80, 0x80, 0x80, 0x01], 1));
    assert!(!notas::validar(&[0x80, 0x80, 0x80, 0x80, 0x80, 0x80, 0x01], 1));
    assert!(!notas::validar(&[0xff, 0xff, 0xff, 0xff, 0x7f], 1));
}

#[cfg(feature = "fusion")]
fn base() -> (Vec<i32>, Vec<u8>, Vec<u8>, Vec<i32>, Vec<u8>, Vec<u8>, Vec<u8>) {
    let g_t: Vec<i32> = (1..=10).map(|x| x * 1000).collect();
    let mut n_t = g_t.clone();
    n_t[0] = 1020;
    n_t[1] = 2010;
    n_t.push(15000);
    (g_t, vec![0; 10], vec![1; 10], n_t, vec![0; 11], vec![0xff, 0xff, 0x0f], vec![0xff, 0xff, 0x0f])
}

#[cfg(feature = "fusion")]
fn entrada<'a>(
    b: &'a (Vec<i32>, Vec<u8>, Vec<u8>, Vec<i32>, Vec<u8>, Vec<u8>, Vec<u8>),
    conf: f32,
) -> Entrada<'a> {
    Entrada {
        g_t: &b.0,
        g_k: &b.1,
        g_v: &b.2,
        g_n: 10,
        n_t: &b.3,
        n_k: &b.4,
        n_n: 11,
        mascara_g: &b.5,
        mascara_n: &b.6,
        duracion_ms: 20000,
        confianza: conf,
        max_notas: 3000,
        tope_salida: 21,
        largo_mascara: 3,
    }
}

#[cfg(feature = "fusion")]
#[test]
fn fusion_dorada_promedia_suma_votos_y_agrega() {
    let b = base();
    let s = fusion::fusionar(&entrada(&b, 0.9)).unwrap();
    assert_eq!(s.t, vec![1010, 2005, 3000, 4000, 5000, 6000, 7000, 8000, 9000, 10000, 15000]);
    assert_eq!(s.v, vec![2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1]);
    assert_eq!(s.k, vec![0; 11]);
    assert_eq!(s.mascara, vec![0xff, 0xff, 0x0f]);
}

#[cfg(feature = "fusion")]
#[test]
fn fusion_rechaza_por_confianza_y_por_alineacion() {
    let b = base();
    assert_eq!(fusion::fusionar(&entrada(&b, 0.5)).err(), Some(fusion::RECHAZO_CONFIANZA));
    let mut c = base();
    c.4 = vec![1; 11];
    assert_eq!(fusion::fusionar(&entrada(&c, 0.9)).err(), Some(fusion::RECHAZO_ALINEACION));
    assert!(fusion::fusionar(&entrada(&b, f32::NAN)).is_ok());
}

#[cfg(feature = "fusion")]
#[test]
fn fusion_respeta_el_tope() {
    let b = base();
    let mut e = entrada(&b, 0.9);
    e.max_notas = 4;
    assert_eq!(fusion::fusionar(&e).unwrap().t.len(), 4);
    e.max_notas = 100;
    e.tope_salida = 6;
    assert_eq!(fusion::fusionar(&e).unwrap().t.len(), 6);
}

#[cfg(feature = "fusion")]
#[test]
fn ritmo_dorado() {
    let mut s = [0f64; 3];
    let r = fusion::refinar_ritmo(500.0, 100.0, 80, 3, 505.0, 110.0, 90, 0, &mut s);
    assert_eq!(r, fusion::RITMO_FUSIONADO);
    assert!((s[0] - 501.3623).abs() < 1e-3, "{}", s[0]);
    assert!((s[1] - 102.7246).abs() < 1e-3, "{}", s[1]);
    assert_eq!(s[2], 90.0);
    assert_eq!(fusion::refinar_ritmo(0.0, 0.0, 0, 0, 400.0, 450.0, 70, 50, &mut s), fusion::RITMO_REEMPLAZADO);
    assert_eq!(s, [400.0, 0.0, 70.0]);
    assert_eq!(fusion::refinar_ritmo(500.0, 100.0, 80, 5, 700.0, 10.0, 99, 0, &mut s), fusion::RITMO_IGUAL);
    assert_eq!(s, [500.0, 100.0, 80.0]);
    assert_eq!(fusion::refinar_ritmo(500.0, 100.0, 50, 1, 700.0, 10.0, 99, 0, &mut s), fusion::RITMO_REEMPLAZADO);
}

#[cfg(feature = "indice")]
#[test]
fn indice_busca_por_hash_y_tolerancia() {
    let mut i = crate::indice::Indice::nuevo();
    for k in 0..1000i64 {
        assert_eq!(i.agregar(k * 7919 + 1, 240_000 + (k % 3) as i32 * 10), k as i32);
    }
    assert_eq!(i.buscar(5 * 7919 + 1, 240_000 + 20, 100), 5);
    assert_eq!(i.buscar(5 * 7919 + 1, 500_000, 100), -1);
    assert_eq!(i.buscar(2, 240_000, 100), -1);
    i.agregar(42, 1000);
    i.agregar(42, 1100);
    assert_eq!(i.buscar(42, 1090, 500), 1001);
    i.limpiar();
    assert_eq!(i.buscar(1, 240_000, 100), -1);
}

#[test]
#[ignore]
fn medida_decodificar_grande() {
    let mut x = Xor(12345);
    let mut bufs: Vec<(Vec<u8>, Vec<u8>)> = Vec::new();
    let mut cants: Vec<i32> = Vec::new();
    for _ in 0..5000 {
        let cant = 1600 + (x.sig() % 900) as usize;
        let mut nb = Vec::new();
        for _ in 0..cant {
            let d = (x.sig() % 400) as u32;
            let v = (d << 2) | (x.sig() % 3) as u32;
            let mut v = v;
            while v >= 0x80 {
                nb.push(((v & 0x7f) | 0x80) as u8);
                v >>= 7;
            }
            nb.push(v as u8);
        }
        let votos = vec![3u8; (cant + 1) / 2];
        cants.push(cant as i32);
        bufs.push((nb, votos));
    }
    let canciones: Vec<codec::Cancion> = bufs
        .iter()
        .enumerate()
        .map(|(i, (nb, vo))| codec::Cancion {
            hash: i as i64,
            duracion: 200000,
            ultimo: 1,
            cantidad: cants[i],
            escuchas: 3,
            periodo: 500.0,
            fase: 10.0,
            confianza: 50,
            titulo: b"titulo",
            artista: b"artista",
            mascara: &[0u8; 40],
            notas: nb,
            votos: vo,
            duraciones: &[],
        })
        .collect();
    let datos = codec::codificar(&canciones);
    let t = std::time::Instant::now();
    let r = codec::decodificar(&datos);
    println!("decodificar sin empacar: {:?} ok={}", t.elapsed(), r.is_some());
    let t = std::time::Instant::now();
    let p = decodificar_indexado(&datos);
    println!("decodificar+empacar: {:?} {} bytes", t.elapsed(), p.len());
    let t = std::time::Instant::now();
    let e = codificar_empacado(&reconstruir(&datos, &p)).unwrap();
    println!("desempacar+codificar: {:?} igual={}", t.elapsed(), e == datos);
    let t = std::time::Instant::now();
    let c = crc32fast::hash(&datos);
    println!("crc: {:?} {}", t.elapsed(), c);
}

#[cfg(feature = "fusion")]
#[test]
#[ignore]
fn medida_fusion() {
    let mut x = Xor(777);
    for n in [350usize, 3000] {
        let mut g_t = Vec::new();
        let mut t = 500i32;
        for _ in 0..n {
            t += 300 + (x.sig() % 400) as i32;
            g_t.push(t);
        }
        let g_k: Vec<u8> = (0..n).map(|_| (x.sig() % 3) as u8).collect();
        let mut nl: Vec<(i32, u8)> = Vec::new();
        for i in 0..n {
            if x.sig() % 10 < 9 {
                nl.push((g_t[i] + (x.sig() % 81) as i32 - 40, g_k[i]));
            }
        }
        for _ in 0..n / 10 {
            nl.push(((x.sig() % t as u64) as i32, (x.sig() % 3) as u8));
        }
        nl.sort();
        let n_t: Vec<i32> = nl.iter().map(|p| p.0.max(0)).collect();
        let n_k: Vec<u8> = nl.iter().map(|p| p.1).collect();
        let dur = (n * 700 + 5000) as i32;
        let m = vec![0xffu8; (dur as usize / 1000 + 8) / 8];
        let g_v = vec![3u8; n];
        let e = Entrada {
            g_t: &g_t, g_k: &g_k, g_v: &g_v, g_n: n, n_t: &n_t, n_k: &n_k, n_n: n_t.len(),
            mascara_g: &m, mascara_n: &m, duracion_ms: dur, confianza: 0.9, max_notas: 3000,
            tope_salida: (n * 2).min(3000), largo_mascara: m.len(),
        };
        let reps = 20000;
        let t0 = std::time::Instant::now();
        let mut s = 0usize;
        for _ in 0..reps {
            s += fusion::fusionar(&e).map(|r| r.t.len()).unwrap_or(0);
        }
        println!("fusion n={} {:.2} us/llamada (s={})", n, t0.elapsed().as_secs_f64() * 1e6 / reps as f64, s);
    }
}
