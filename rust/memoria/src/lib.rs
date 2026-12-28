mod codec;
#[cfg(feature = "fusion")]
mod fusion;
#[cfg(feature = "indice")]
mod indice;
mod notas;
#[cfg(test)]
mod pruebas;

use jni::objects::{JByteArray, JClass};
#[cfg(feature = "fusion")]
use jni::objects::{JDoubleArray, JIntArray};
#[cfg(feature = "fusion")]
use jni::sys::{jdouble, jfloat};
#[cfg(feature = "indice")]
use jni::sys::jlong;
use jni::sys::{jbyteArray, jint};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};

pub const VERSION_ABI: i32 = 1;
const ST_RECHAZADO: u8 = 1;
const ST_ERROR: u8 = 2;

pub fn decodificar_indexado(datos: &[u8]) -> Vec<u8> {
    match catch_unwind(AssertUnwindSafe(|| codec::decodificar(datos).map(|l| codec::indexar(datos, &l)))) {
        Ok(Some(v)) => v,
        Ok(None) => vec![ST_RECHAZADO],
        Err(_) => vec![ST_ERROR],
    }
}

pub fn codificar_empacado(d: &[u8]) -> Option<Vec<u8>> {
    catch_unwind(AssertUnwindSafe(|| {
        let canciones = codec::desempacar(d)?;
        Some(codec::codificar(&canciones))
    }))
    .ok()
    .flatten()
}

#[no_mangle]
pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nVersion(_env: JNIEnv, _c: JClass) -> jint {
    VERSION_ABI
}

#[no_mangle]
pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nDecodificar(
    env: JNIEnv,
    _c: JClass,
    datos: JByteArray,
) -> jbyteArray {
    let r = catch_unwind(AssertUnwindSafe(|| {
        let d = env.convert_byte_array(&datos).ok()?;
        let salida = decodificar_indexado(&d);
        drop(d);
        env.byte_array_from_slice(&salida).ok().map(|a| a.into_raw())
    }));
    match r {
        Ok(Some(a)) => a,
        _ => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nCodificar(
    env: JNIEnv,
    _c: JClass,
    empacado: JByteArray,
) -> jbyteArray {
    let r = catch_unwind(AssertUnwindSafe(|| {
        let d = env.convert_byte_array(&empacado).ok()?;
        let salida = codificar_empacado(&d)?;
        drop(d);
        env.byte_array_from_slice(&salida).ok().map(|a| a.into_raw())
    }));
    match r {
        Ok(Some(a)) => a,
        _ => std::ptr::null_mut(),
    }
}

#[cfg(feature = "fusion")]
mod fusion_jni {
    use super::*;

    fn bytes_a_i8(v: &[u8]) -> Vec<i8> {
        v.iter().map(|&b| b as i8).collect()
    }

    fn leer_ints(env: &JNIEnv, a: &JIntArray) -> Option<Vec<i32>> {
        let n = env.get_array_length(a).ok()? as usize;
        let mut v = vec![0i32; n];
        env.get_int_array_region(a, 0, &mut v).ok()?;
        Some(v)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nFusionar(
        env: JNIEnv,
        _c: JClass,
        g_t: JIntArray,
        g_k: JByteArray,
        g_v: JByteArray,
        g_n: jint,
        n_t: JIntArray,
        n_k: JByteArray,
        n_n: jint,
        mascara_g: JByteArray,
        mascara_n: JByteArray,
        duracion_ms: jint,
        confianza: jfloat,
        max_notas: jint,
        out_t: JIntArray,
        out_k: JByteArray,
        out_v: JByteArray,
        out_mascara: JByteArray,
    ) -> jint {
        let r = catch_unwind(AssertUnwindSafe(|| -> Option<i32> {
            if g_n < 0 || n_n < 0 {
                return Some(fusion::ERROR_ENTRADA);
            }
            let gt = leer_ints(&env, &g_t)?;
            let gk = env.convert_byte_array(&g_k).ok()?;
            let gv = env.convert_byte_array(&g_v).ok()?;
            let nt = leer_ints(&env, &n_t)?;
            let nk = env.convert_byte_array(&n_k).ok()?;
            let mg = env.convert_byte_array(&mascara_g).ok()?;
            let mn = env.convert_byte_array(&mascara_n).ok()?;
            let tope = env.get_array_length(&out_t).ok()? as usize;
            let len_k = env.get_array_length(&out_k).ok()? as usize;
            let len_v = env.get_array_length(&out_v).ok()? as usize;
            let len_m = env.get_array_length(&out_mascara).ok()? as usize;
            let e = fusion::Entrada {
                g_t: &gt,
                g_k: &gk,
                g_v: &gv,
                g_n: g_n as usize,
                n_t: &nt,
                n_k: &nk,
                n_n: n_n as usize,
                mascara_g: &mg,
                mascara_n: &mn,
                duracion_ms,
                confianza,
                max_notas,
                tope_salida: tope.min(len_k).min(len_v),
                largo_mascara: len_m,
            };
            match fusion::fusionar(&e) {
                Err(c) => Some(c),
                Ok(s) => {
                    let n = s.t.len();
                    env.set_int_array_region(&out_t, 0, &s.t).ok()?;
                    env.set_byte_array_region(&out_k, 0, &bytes_a_i8(&s.k)).ok()?;
                    env.set_byte_array_region(&out_v, 0, &bytes_a_i8(&s.v)).ok()?;
                    env.set_byte_array_region(&out_mascara, 0, &bytes_a_i8(&s.mascara)).ok()?;
                    Some(n as i32)
                }
            }
        }));
        match r {
            Ok(Some(v)) => v,
            _ => fusion::ERROR_ENTRADA,
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nRefinarRitmo(
        env: JNIEnv,
        _c: JClass,
        periodo_g: jdouble,
        fase_g: jdouble,
        confianza_g: jint,
        escuchas: jint,
        periodo_n: jdouble,
        fase_n: jdouble,
        confianza_n: jint,
        desfase_ms: jint,
        salida: JDoubleArray,
    ) -> jint {
        let r = catch_unwind(AssertUnwindSafe(|| -> Option<i32> {
            let mut s = [0f64; 3];
            let res = fusion::refinar_ritmo(
                periodo_g, fase_g, confianza_g, escuchas, periodo_n, fase_n, confianza_n, desfase_ms, &mut s,
            );
            env.set_double_array_region(&salida, 0, &s).ok()?;
            Some(res)
        }));
        match r {
            Ok(Some(v)) => v,
            _ => fusion::ERROR_ENTRADA,
        }
    }
}

#[cfg(feature = "indice")]
mod indice_jni {
    use super::*;
    use std::sync::Mutex;

    static INDICE: Mutex<Option<crate::indice::Indice>> = Mutex::new(None);

    fn con<R>(f: impl FnOnce(&mut crate::indice::Indice) -> R) -> Option<R> {
        let mut g = INDICE.lock().ok()?;
        Some(f(g.get_or_insert_with(crate::indice::Indice::nuevo)))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nIndiceLimpiar(_e: JNIEnv, _c: JClass) {
        let _ = catch_unwind(|| con(|i| i.limpiar()));
    }

    #[no_mangle]
    pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nIndiceAgregar(
        _e: JNIEnv,
        _c: JClass,
        hash: jlong,
        dur: jint,
    ) -> jint {
        catch_unwind(|| con(|i| i.agregar(hash, dur))).ok().flatten().unwrap_or(-1)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_dremarc_juegoderitmo_MotorNativo_nIndiceBuscar(
        _e: JNIEnv,
        _c: JClass,
        hash: jlong,
        dur: jlong,
        tol: jlong,
    ) -> jint {
        catch_unwind(|| con(|i| i.buscar(hash, dur, tol))).ok().flatten().unwrap_or(-1)
    }
}
