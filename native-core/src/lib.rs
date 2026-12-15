//! Nhân Rust của Ellen Joe Launcher (thư viện `ejcore` cho Android).
//!
//! Phần nặng của launcher ở giai đoạn engine sẽ nằm ở Rust/C++ (xác thực hash,
//! giải nén .mrpack/.zip, tải song song) thay vì Kotlin thuần để tiết kiệm CPU/RAM.
//! Bản này đã nối thật vào app: kiểm tra SHA-1 của file tải từ Mojang/Modrinth
//! bằng Rust qua JNI, có Kotlin `MessageDigest` dự phòng khi máy không có `.so`.

use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jboolean, jstring, JNI_TRUE};
use jni::JNIEnv;
use std::ptr::null_mut;

/// Tính SHA-1 của dữ liệu và trả về dạng hex thường (40 ký tự).
pub fn sha1_hex(data: &[u8]) -> String {
    sha1_digest(data)
        .iter()
        .map(|b| format!("{b:02x}"))
        .collect()
}

/// So khớp SHA-1 không phân biệt hoa thường. Chuỗi rỗng coi như "không có hash để kiểm tra".
pub fn verify_sha1(data: &[u8], expected_hex: &str) -> bool {
    let expected = expected_hex.trim();
    expected.is_empty() || sha1_hex(data).eq_ignore_ascii_case(expected)
}

fn sha1_digest(data: &[u8]) -> [u8; 20] {
    let mut h: [u32; 5] = [0x67452301, 0xEFCDAB89, 0x98BADCFE, 0x10325476, 0xC3D2E1F0];

    // Padding theo chuẩn SHA-1: 0x80, các byte 0, rồi độ dài bit dạng 64-bit big-endian.
    let bit_len = (data.len() as u64).wrapping_mul(8);
    let mut msg = Vec::with_capacity(data.len() + 72);
    msg.extend_from_slice(data);
    msg.push(0x80);
    while msg.len() % 64 != 56 {
        msg.push(0);
    }
    msg.extend_from_slice(&bit_len.to_be_bytes());

    for chunk in msg.chunks_exact(64) {
        let mut w = [0u32; 80];
        for i in 0..16 {
            w[i] = u32::from_be_bytes([
                chunk[i * 4],
                chunk[i * 4 + 1],
                chunk[i * 4 + 2],
                chunk[i * 4 + 3],
            ]);
        }
        for i in 16..80 {
            w[i] = (w[i - 3] ^ w[i - 8] ^ w[i - 14] ^ w[i - 16]).rotate_left(1);
        }

        let (mut a, mut b, mut c, mut d, mut e) = (h[0], h[1], h[2], h[3], h[4]);
        for (i, &wi) in w.iter().enumerate() {
            let (f, k) = match i {
                0..=19 => ((b & c) | ((!b) & d), 0x5A827999u32),
                20..=39 => (b ^ c ^ d, 0x6ED9EBA1),
                40..=59 => ((b & c) | (b & d) | (c & d), 0x8F1BBCDC),
                _ => (b ^ c ^ d, 0xCA62C1D6),
            };
            let tmp = a
                .rotate_left(5)
                .wrapping_add(f)
                .wrapping_add(e)
                .wrapping_add(k)
                .wrapping_add(wi);
            e = d;
            d = c;
            c = b.rotate_left(30);
            b = a;
            a = tmp;
        }
        h[0] = h[0].wrapping_add(a);
        h[1] = h[1].wrapping_add(b);
        h[2] = h[2].wrapping_add(c);
        h[3] = h[3].wrapping_add(d);
        h[4] = h[4].wrapping_add(e);
    }

    let mut out = [0u8; 20];
    for (i, v) in h.iter().enumerate() {
        out[i * 4..i * 4 + 4].copy_from_slice(&v.to_be_bytes());
    }
    out
}

fn bytes_from_jarray(env: &mut JNIEnv, input: JByteArray) -> Vec<u8> {
    match env.convert_byte_array(input) {
        Ok(v) => v.iter().map(|b| *b as u8).collect(),
        Err(_) => Vec::new(),
    }
}

/// JNI: `NativeCore.sha1Hex(ByteArray): String`
#[no_mangle]
pub extern "system" fn Java_com_ellenjoe_launcher_NativeCore_sha1Hex(
    mut env: JNIEnv,
    _class: JClass,
    input: JByteArray,
) -> jstring {
    let data = bytes_from_jarray(&mut env, input);
    match env.new_string(sha1_hex(&data)) {
        Ok(s) => s.into_raw(),
        Err(_) => null_mut(),
    }
}

/// JNI: `NativeCore.verifySha1(ByteArray, String): Boolean`
#[no_mangle]
pub extern "system" fn Java_com_ellenjoe_launcher_NativeCore_verifySha1(
    mut env: JNIEnv,
    _class: JClass,
    input: JByteArray,
    expected: JString,
) -> jboolean {
    let data = bytes_from_jarray(&mut env, input);
    let expected_str = env
        .get_string(&expected)
        .map(|s| s.to_string_lossy().into_owned())
        .unwrap_or_default();
    if verify_sha1(&data, &expected_str) {
        JNI_TRUE as jboolean
    } else {
        0
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn known_vectors() {
        assert_eq!(sha1_hex(b""), "da39a3ee5e6b4b0d3255bfef95601890afd80709");
        assert_eq!(sha1_hex(b"abc"), "a9993e364706816aba3e25717850c26c9cd0d89d");
        assert_eq!(
            sha1_hex(b"abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq"),
            "84983e441c3bd26ebaae4aa1f95129e5e54670f1"
        );
    }

    #[test]
    fn verify_is_case_insensitive() {
        assert!(verify_sha1(b"abc", "A9993E364706816ABA3E25717850C26C9CD0D89D"));
        assert!(!verify_sha1(b"abc", "00003e364706816aba3e25717850c26c9cd0d89d"));
        assert!(verify_sha1(b"abc", ""));
    }
}
