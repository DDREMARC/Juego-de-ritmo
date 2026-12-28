pub fn validar(datos: &[u8], cantidad: usize) -> bool {
    if cantidad > datos.len() {
        return false;
    }
    let mut p = 0usize;
    let mut prev: i64 = 0;
    for _ in 0..cantidad {
        let mut v: u64 = 0;
        let mut shift = 0u32;
        loop {
            if p >= datos.len() || shift > 35 {
                return false;
            }
            let b = datos[p] as u64;
            p += 1;
            v |= (b & 0x7F) << shift;
            if b < 0x80 {
                break;
            }
            shift += 7;
        }
        prev += (v >> 2) as i64;
        if prev > i32::MAX as i64 {
            return false;
        }
    }
    true
}
