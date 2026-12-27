use jni::objects::{JByteArray, JClass, JDoubleArray};
use jni::sys::{jdouble, jint};
use jni::JNIEnv;

const GRADIENT: [[f64; 3]; 16] = [
    [1.0, 1.0, 0.0], [-1.0, 1.0, 0.0], [1.0, -1.0, 0.0], [-1.0, -1.0, 0.0],
    [1.0, 0.0, 1.0], [-1.0, 0.0, 1.0], [1.0, 0.0, -1.0], [-1.0, 0.0, -1.0],
    [0.0, 1.0, 1.0], [0.0, -1.0, 1.0], [0.0, 1.0, -1.0], [0.0, -1.0, -1.0],
    [1.0, 1.0, 0.0], [0.0, -1.0, 1.0], [-1.0, 1.0, 0.0], [0.0, -1.0, -1.0],
];

fn perm(p: &[i8; 256], i: i32) -> i32 {
    p[(i & 255) as usize] as u8 as i32
}

fn grad(index: i32, x: f64, y: f64, z: f64) -> f64 {
    let g = GRADIENT[(index & 15) as usize];
    g[0] * x + g[1] * y + g[2] * z
}

fn floor(v: f64) -> i32 {
    let i = v as i32;
    if v < i as f64 { i - 1 } else { i }
}

fn smooth(t: f64) -> f64 {
    t * t * t * (t * (t * 6.0 - 15.0) + 10.0)
}

fn lerp(t: f64, a: f64, b: f64) -> f64 {
    a + t * (b - a)
}

fn noise(p: &[i8; 256], x: f64, y: f64, z: f64) -> f64 {
    let (gx, gy, gz) = (floor(x), floor(y), floor(z));
    let (dx, dy, dz) = (x - gx as f64, y - gy as f64, z - gz as f64);

    let i = perm(p, gx);
    let j = perm(p, gx.wrapping_add(1));
    let k = perm(p, i.wrapping_add(gy));
    let l = perm(p, i.wrapping_add(gy).wrapping_add(1));
    let m = perm(p, j.wrapping_add(gy));
    let n = perm(p, j.wrapping_add(gy).wrapping_add(1));

    let d0 = grad(perm(p, k.wrapping_add(gz)), dx, dy, dz);
    let d1 = grad(perm(p, m.wrapping_add(gz)), dx - 1.0, dy, dz);
    let d2 = grad(perm(p, l.wrapping_add(gz)), dx, dy - 1.0, dz);
    let d3 = grad(perm(p, n.wrapping_add(gz)), dx - 1.0, dy - 1.0, dz);
    let d4 = grad(perm(p, k.wrapping_add(gz).wrapping_add(1)), dx, dy, dz - 1.0);
    let d5 = grad(perm(p, m.wrapping_add(gz).wrapping_add(1)), dx - 1.0, dy, dz - 1.0);
    let d6 = grad(perm(p, l.wrapping_add(gz).wrapping_add(1)), dx, dy - 1.0, dz - 1.0);
    let d7 = grad(perm(p, n.wrapping_add(gz).wrapping_add(1)), dx - 1.0, dy - 1.0, dz - 1.0);

    let (sx, sy, sz) = (smooth(dx), smooth(dy), smooth(dz));
    lerp(
        sz,
        lerp(sy, lerp(sx, d0, d1), lerp(sx, d2, d3)),
        lerp(sy, lerp(sx, d4, d5), lerp(sx, d6, d7)),
    )
}

#[no_mangle]
pub extern "system" fn Java_com_tsuo1951_rustcore_NoiseBenchmark_fill<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    permutation: JByteArray<'local>,
    xo: jdouble,
    yo: jdouble,
    zo: jdouble,
    step: jdouble,
    size: jint,
    out: JDoubleArray<'local>,
) {
    let mut p = [0i8; 256];
    if env.get_byte_array_region(&permutation, 0, &mut p).is_err() {
        return;
    }
    let n = size.clamp(0, 128);
    let mut values = Vec::with_capacity((n * n * n) as usize);
    for x in 0..n {
        for y in 0..n {
            for z in 0..n {
                values.push(noise(
                    &p,
                    x as f64 * step + xo,
                    y as f64 * step + yo,
                    z as f64 * step + zo,
                ));
            }
        }
    }
    let _ = env.set_double_array_region(&out, 0, &values);
}
