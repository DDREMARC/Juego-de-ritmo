pub struct Indice {
    hashes: Vec<i64>,
    duraciones: Vec<i32>,
    tabla: Vec<i32>,
}

impl Indice {
    pub fn nuevo() -> Self {
        Indice { hashes: Vec::new(), duraciones: Vec::new(), tabla: vec![0; 16] }
    }

    pub fn limpiar(&mut self) {
        self.hashes.clear();
        self.duraciones.clear();
        self.tabla.iter_mut().for_each(|x| *x = 0);
    }

    fn ranura(hash: i64) -> usize {
        let h = hash.wrapping_mul(-0x61c8864680b583ebi64);
        (((h as u64) >> 32) as u32 ^ (h as u32)) as usize
    }

    fn insertar(&mut self, pos: usize) {
        let mascara = self.tabla.len() - 1;
        let mut r = Self::ranura(self.hashes[pos]) & mascara;
        while self.tabla[r] != 0 {
            r = (r + 1) & mascara;
        }
        self.tabla[r] = pos as i32 + 1;
    }

    pub fn agregar(&mut self, hash: i64, duracion_ms: i32) -> i32 {
        if (self.hashes.len() + 1) * 2 > self.tabla.len() {
            let nuevo = self.tabla.len() * 2;
            self.tabla = vec![0; nuevo];
            for p in 0..self.hashes.len() {
                self.insertar(p);
            }
        }
        let pos = self.hashes.len();
        self.hashes.push(hash);
        self.duraciones.push(duracion_ms);
        self.insertar(pos);
        pos as i32
    }

    pub fn buscar(&self, hash: i64, duracion_ms: i64, tolerancia_ms: i64) -> i32 {
        let mascara = self.tabla.len() - 1;
        let mut r = Self::ranura(hash) & mascara;
        let mut mejor = -1i32;
        let mut mejor_d = i64::MAX;
        loop {
            let v = self.tabla[r];
            if v == 0 {
                return mejor;
            }
            let p = (v - 1) as usize;
            if self.hashes[p] == hash {
                let d = (self.duraciones[p] as i64 - duracion_ms).abs();
                if d <= tolerancia_ms && d < mejor_d {
                    mejor = p as i32;
                    mejor_d = d;
                }
            }
            r = (r + 1) & mascara;
        }
    }
}
