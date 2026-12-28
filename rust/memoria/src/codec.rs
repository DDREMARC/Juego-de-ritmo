use crate::notas;

pub const VERSION: u8 = 4;
pub const VERSION_3: u8 = 3;
pub const VERSION_2: u8 = 2;
pub const VERSION_1: u8 = 1;
pub const MAX_MASCARA: i32 = 512;
pub const MAX_NOTAS: i32 = 3000;
pub const MAX_DURACION_MS: i32 = 30 * 60 * 1000;
pub const MAX_BYTES_DE_NOTAS: i32 = MAX_NOTAS * 5 + 1;
pub const MAX_BYTES_DE_CADENA: i32 = 512;
pub const MAX_ESCUCHAS: i32 = 100_000;
pub const CABECERA_CANCION: usize = 64;

#[derive(Default, Clone)]
pub struct Cancion<'a> {
    pub hash: i64,
    pub duracion: i32,
    pub ultimo: i64,
    pub cantidad: i32,
    pub escuchas: i32,
    pub periodo: f32,
    pub fase: f32,
    pub confianza: i32,
    pub titulo: &'a [u8],
    pub artista: &'a [u8],
    pub mascara: &'a [u8],
    pub notas: &'a [u8],
    pub votos: &'a [u8],
    pub duraciones: &'a [u8],
}

struct Lector<'a> {
    d: &'a [u8],
    p: usize,
}

impl<'a> Lector<'a> {
    fn restante(&self) -> usize {
        self.d.len() - self.p
    }

    fn bytes(&mut self, n: usize) -> Option<&'a [u8]> {
        if n > self.restante() {
            return None;
        }
        let s = &self.d[self.p..self.p + n];
        self.p += n;
        Some(s)
    }

    fn u8(&mut self) -> Option<u8> {
        Some(self.bytes(1)?[0])
    }

    fn u16(&mut self) -> Option<u16> {
        let b = self.bytes(2)?;
        Some(u16::from_be_bytes([b[0], b[1]]))
    }

    fn i32(&mut self) -> Option<i32> {
        let b = self.bytes(4)?;
        Some(i32::from_be_bytes([b[0], b[1], b[2], b[3]]))
    }

    fn i64(&mut self) -> Option<i64> {
        let b = self.bytes(8)?;
        Some(i64::from_be_bytes([b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]]))
    }

    fn f32(&mut self) -> Option<f32> {
        Some(f32::from_bits(self.i32()? as u32))
    }

    fn var(&mut self) -> Option<i32> {
        let mut v: u32 = 0;
        let mut desplazamiento = 0u32;
        loop {
            let b = self.u8()? as u32;
            if desplazamiento == 28 && b > 7 {
                return None;
            }
            v |= (b & 0x7F) << desplazamiento;
            if b < 0x80 {
                return Some(v as i32);
            }
            desplazamiento += 7;
            if desplazamiento > 28 {
                return None;
            }
        }
    }

    fn cadena(&mut self) -> Option<&'a [u8]> {
        let largo = self.var()?;
        if largo > MAX_BYTES_DE_CADENA {
            return None;
        }
        self.bytes(largo as usize)
    }
}

pub struct Lectura<'a> {
    pub migrada: bool,
    pub canciones: Vec<Cancion<'a>>,
}

pub fn decodificar(datos: &[u8]) -> Option<Lectura<'_>> {
    if datos.len() < 5 {
        return None;
    }
    let cuerpo = datos.len() - 4;
    let esperado = u32::from_be_bytes([datos[cuerpo], datos[cuerpo + 1], datos[cuerpo + 2], datos[cuerpo + 3]]);
    if esperado != crc32fast::hash(&datos[..cuerpo]) {
        return None;
    }
    let mut l = Lector { d: &datos[..cuerpo], p: 0 };
    let version = l.u8()?;
    let canciones = match version {
        VERSION | VERSION_3 | VERSION_2 => leer_nueva(&mut l, version)?,
        VERSION_1 => leer_vieja(&mut l)?,
        _ => return None,
    };
    if l.restante() != 0 {
        return None;
    }
    Some(Lectura { migrada: version == VERSION_1, canciones })
}

fn leer_nueva<'a>(l: &mut Lector<'a>, version: u8) -> Option<Vec<Cancion<'a>>> {
    let n = l.var()?;
    if (n as i64) * 20 > l.restante() as i64 {
        return None;
    }
    let mut v = Vec::with_capacity(n as usize);
    for _ in 0..n {
        let hash = l.i64()?;
        let dur = l.var()?;
        let ult = l.i64()?;
        let cant = l.var()?;
        let lm = l.var()?;
        let ln = l.var()?;
        let banderas = l.u8()?;
        let mut escuchas = if cant > 0 { 1 } else { 0 };
        if version >= VERSION_3 {
            escuchas = l.var()?;
            if escuchas > MAX_ESCUCHAS {
                return None;
            }
        }
        let mut periodo = 0f32;
        let mut fase = 0f32;
        let mut conf = 0i32;
        if banderas & 1 != 0 {
            periodo = l.f32()?;
            fase = l.f32()?;
            conf = l.u8()? as i32;
        }
        let titulo = l.cadena()?;
        let artista = l.cadena()?;
        if dur > MAX_DURACION_MS || cant > MAX_NOTAS || lm > MAX_MASCARA || ln > MAX_BYTES_DE_NOTAS {
            return None;
        }
        if ult < 0 || conf > 100 || periodo.is_nan() || fase.is_nan() || periodo < 0f32 {
            return None;
        }
        let m = l.bytes(lm as usize)?;
        let nb = l.bytes(ln as usize)?;
        let mut vb: &[u8] = &[];
        if version >= VERSION_3 && banderas & 2 != 0 {
            vb = l.bytes(((cant + 1) / 2) as usize)?;
        }
        let mut db: &[u8] = &[];
        if version >= VERSION && banderas & 4 != 0 {
            db = l.bytes(cant as usize)?;
        }
        if !notas::validar(nb, cant as usize) {
            return None;
        }
        v.push(Cancion {
            hash,
            duracion: dur,
            ultimo: ult,
            cantidad: cant,
            escuchas,
            periodo,
            fase,
            confianza: conf,
            titulo,
            artista,
            mascara: m,
            notas: nb,
            votos: vb,
            duraciones: db,
        });
    }
    Some(v)
}

fn leer_vieja<'a>(l: &mut Lector<'a>) -> Option<Vec<Cancion<'a>>> {
    let n = l.u16()? as usize;
    let mut v = Vec::with_capacity(n.min(l.restante() / 20 + 1));
    for _ in 0..n {
        let hash = l.i64()?;
        let dur = l.i32()?;
        let ult = l.i32()?;
        let cant = l.u16()? as i32;
        let lm = l.u16()? as i32;
        let ln = l.i32()?;
        if dur < 0 || dur > MAX_DURACION_MS || cant > MAX_NOTAS || ln < 0 || ln > MAX_BYTES_DE_NOTAS || lm > MAX_MASCARA {
            return None;
        }
        let m = l.bytes(lm as usize)?;
        let nb = l.bytes(ln as usize)?;
        if !notas::validar(nb, cant as usize) {
            return None;
        }
        v.push(Cancion {
            hash,
            duracion: dur,
            ultimo: ult as i64,
            cantidad: cant,
            escuchas: if cant > 0 { 1 } else { 0 },
            periodo: 0.0,
            fase: 0.0,
            confianza: 0,
            titulo: &[],
            artista: &[],
            mascara: m,
            notas: nb,
            votos: &[],
            duraciones: &[],
        });
    }
    Some(v)
}

fn escribir_var(out: &mut Vec<u8>, valor: i32) {
    let mut v = valor as u32;
    while v & !0x7F != 0 {
        out.push(((v & 0x7F) | 0x80) as u8);
        v >>= 7;
    }
    out.push(v as u8);
}

fn bits_f32(f: f32) -> u32 {
    if f.is_nan() {
        0x7fc0_0000
    } else {
        f.to_bits()
    }
}

pub fn codificar(canciones: &[Cancion<'_>]) -> Vec<u8> {
    let mut estimado = 16usize;
    for c in canciones {
        estimado += 48 + c.titulo.len() + c.artista.len() + c.mascara.len() + c.notas.len() + c.votos.len() + c.duraciones.len();
    }
    let mut out = Vec::with_capacity(estimado + 4);
    out.push(VERSION);
    escribir_var(&mut out, canciones.len() as i32);
    for c in canciones {
        out.extend_from_slice(&c.hash.to_be_bytes());
        escribir_var(&mut out, c.duracion);
        out.extend_from_slice(&c.ultimo.to_be_bytes());
        escribir_var(&mut out, c.cantidad);
        escribir_var(&mut out, c.mascara.len() as i32);
        escribir_var(&mut out, c.notas.len() as i32);
        let con_ritmo = c.periodo > 0f32;
        let con_votos = !c.votos.is_empty();
        let con_duraciones = !c.duraciones.is_empty() && c.duraciones.len() == c.cantidad as usize;
        out.push((if con_ritmo { 1 } else { 0 }) | (if con_votos { 2 } else { 0 }) | (if con_duraciones { 4 } else { 0 }));
        escribir_var(&mut out, c.escuchas);
        if con_ritmo {
            out.extend_from_slice(&bits_f32(c.periodo).to_be_bytes());
            out.extend_from_slice(&bits_f32(c.fase).to_be_bytes());
            out.push(c.confianza as u8);
        }
        escribir_var(&mut out, c.titulo.len() as i32);
        out.extend_from_slice(c.titulo);
        escribir_var(&mut out, c.artista.len() as i32);
        out.extend_from_slice(c.artista);
        out.extend_from_slice(c.mascara);
        out.extend_from_slice(c.notas);
        if con_votos {
            out.extend_from_slice(c.votos);
        }
        if con_duraciones {
            out.extend_from_slice(c.duraciones);
        }
    }
    let crc = crc32fast::hash(&out);
    out.extend_from_slice(&crc.to_be_bytes());
    out
}

pub const CABECERA_INDICE: usize = 88;

fn desplazamiento(datos: &[u8], tramo: &[u8]) -> i32 {
    if tramo.is_empty() {
        return 0;
    }
    (tramo.as_ptr() as usize).wrapping_sub(datos.as_ptr() as usize) as i32
}

pub fn indexar(datos: &[u8], l: &Lectura<'_>) -> Vec<u8> {
    let mut o = Vec::with_capacity(6 + l.canciones.len() * CABECERA_INDICE);
    o.push(0);
    o.push(if l.migrada { 1 } else { 0 });
    o.extend_from_slice(&(l.canciones.len() as u32).to_le_bytes());
    for c in &l.canciones {
        o.extend_from_slice(&c.hash.to_le_bytes());
        o.extend_from_slice(&c.duracion.to_le_bytes());
        o.extend_from_slice(&c.ultimo.to_le_bytes());
        o.extend_from_slice(&c.cantidad.to_le_bytes());
        o.extend_from_slice(&c.escuchas.to_le_bytes());
        o.extend_from_slice(&c.periodo.to_bits().to_le_bytes());
        o.extend_from_slice(&c.fase.to_bits().to_le_bytes());
        o.extend_from_slice(&c.confianza.to_le_bytes());
        for t in [c.titulo, c.artista, c.mascara, c.notas, c.votos, c.duraciones] {
            o.extend_from_slice(&desplazamiento(datos, t).to_le_bytes());
            o.extend_from_slice(&(t.len() as i32).to_le_bytes());
        }
    }
    o
}

fn i32_le(d: &[u8], p: usize) -> Option<i32> {
    Some(i32::from_le_bytes(d.get(p..p + 4)?.try_into().ok()?))
}

fn i64_le(d: &[u8], p: usize) -> Option<i64> {
    Some(i64::from_le_bytes(d.get(p..p + 8)?.try_into().ok()?))
}

pub fn desempacar(d: &[u8]) -> Option<Vec<Cancion<'_>>> {
    let n = u32::from_le_bytes(d.get(0..4)?.try_into().ok()?) as usize;
    if n.checked_mul(CABECERA_CANCION)? > d.len() {
        return None;
    }
    let mut v = Vec::with_capacity(n);
    let mut datos = 4 + n * CABECERA_CANCION;
    for i in 0..n {
        let p = 4 + i * CABECERA_CANCION;
        let mut tramo = |len: i32| -> Option<&[u8]> {
            if len < 0 {
                return None;
            }
            let s = d.get(datos..datos.checked_add(len as usize)?)?;
            datos += len as usize;
            Some(s)
        };
        let lt = i32_le(d, p + 40)?;
        let la = i32_le(d, p + 44)?;
        let lm = i32_le(d, p + 48)?;
        let ln = i32_le(d, p + 52)?;
        let lv = i32_le(d, p + 56)?;
        let ld = i32_le(d, p + 60)?;
        let titulo = tramo(lt)?;
        let artista = tramo(la)?;
        let mascara = tramo(lm)?;
        let notas = tramo(ln)?;
        let votos = tramo(lv)?;
        let duraciones = tramo(ld)?;
        v.push(Cancion {
            hash: i64_le(d, p)?,
            duracion: i32_le(d, p + 8)?,
            ultimo: i64_le(d, p + 12)?,
            cantidad: i32_le(d, p + 20)?,
            escuchas: i32_le(d, p + 24)?,
            periodo: f32::from_bits(i32_le(d, p + 28)? as u32),
            fase: f32::from_bits(i32_le(d, p + 32)? as u32),
            confianza: i32_le(d, p + 36)?,
            titulo,
            artista,
            mascara,
            notas,
            votos,
            duraciones,
        });
    }
    Some(v)
}
