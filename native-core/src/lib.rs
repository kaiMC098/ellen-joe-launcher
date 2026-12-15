//! Nhân Rust của Ellen Joe Launcher (thư viện `ejcore` cho Android).
//!
//! Phần nặng của launcher ở giai đoạn engine sẽ nằm ở Rust/C++ (xác thực hash,
//! giải nén .mrpack/.zip, tải song song) thay vì Kotlin thuần để tiết kiệm CPU/RAM.
//! Bản này đã nối thật vào app: kiểm tra SHA-1 của file tải từ Mojang/Modrinth
//! bằng Rust qua JNI, có Kotlin `MessageDigest` dự phòng khi máy không có `.so`.
//!
//! SHA-1 được tính theo kiểu streaming (`Sha1::update`/`finalize`): dữ liệu
//! được xử lý từng khối 64 byte và chỉ giữ tối đa một khối dở dang trong RAM,
//! thay vì padding trên một bản sao của toàn bộ dữ liệu như trước. Nhờ đó
//! [`sha1_file`] kiểm tra trực tiếp file trên đĩa theo từng chunk 64 KiB mà
//! không cần đọc cả file (~25 MB) vào bộ nhớ.

use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jboolean, jstring, JNI_TRUE};
use jni::JNIEnv;
use std::fs::File;
use std::io::Read;
use std::ptr::null_mut;

/// Kích thước mỗi lần đọc khi băm file từ đĩa trong [`sha1_file`].
const FILE_CHUNK_SIZE: usize = 64 * 1024;

/// Bộ băm SHA-1 streaming: nạp dữ liệu bằng [`update`](Sha1::update) theo
/// từng phần bất kỳ rồi chốt bằng [`finalize`](Sha1::finalize).
///
/// Chỉ duy trì trạng thái 5 số 32-bit, tổng độ dài đã nạp và tối đa một
/// khối 64 byte chưa đủ để xử lý — không bao giờ nhân bản toàn bộ đầu vào.
pub struct Sha1 {
    state: [u32; 5],
    total_len: u64,
    buffer: [u8; 64],
    buffer_len: usize,
}

impl Sha1 {
    pub fn new() -> Self {
        Self {
            state: [0x67452301, 0xEFCDAB89, 0x98BADCFE, 0x10325476, 0xC3D2E1F0],
            total_len: 0,
            buffer: [0u8; 64],
            buffer_len: 0,
        }
    }

    /// Nạp thêm dữ liệu. Các khối 64 byte đầy được xử lý ngay; phần lẻ
    /// (< 64 byte) được giữ lại trong bộ đệm cho lần gọi kế tiếp.
    pub fn update(&mut self, mut data: &[u8]) {
        self.total_len = self.total_len.wrapping_add(data.len() as u64);

        // Điền nốt khối còn dở dang từ lần gọi trước, nếu có.
        if self.buffer_len > 0 {
            let take = (64 - self.buffer_len).min(data.len());
            self.buffer[self.buffer_len..self.buffer_len + take].copy_from_slice(&data[..take]);
            self.buffer_len += take;
            data = &data[take..];
            if self.buffer_len == 64 {
                let block = self.buffer;
                self.process_block(&block);
                self.buffer_len = 0;
            }
        }

        // Xử lý thẳng các khối đầy, không cần sao chép qua bộ đệm.
        while data.len() >= 64 {
            let (block, rest) = data.split_at(64);
            self.process_block(block);
            data = rest;
        }

        // Phần lẻ cuối cùng (< 64 byte) chờ lần update kế tiếp hoặc finalize.
        if !data.is_empty() {
            self.buffer[..data.len()].copy_from_slice(data);
            self.buffer_len = data.len();
        }
    }

    /// Chốt bản băm: áp dụng padding chuẩn SHA-1 (byte `0x80`, các byte 0
    /// tới khi độ dài ≡ 56 mod 64, rồi độ dài bit dạng 64-bit big-endian)
    /// rồi trả về 20 byte digest.
    pub fn finalize(mut self) -> [u8; 20] {
        let bit_len = self.total_len.wrapping_mul(8);

        self.buffer[self.buffer_len] = 0x80;
        self.buffer_len += 1;
        if self.buffer_len > 56 {
            // Không còn chỗ cho 8 byte độ dài trong khối này: xử lý khối
            // hiện tại và bắt đầu khối padding mới toàn số 0.
            for b in &mut self.buffer[self.buffer_len..] {
                *b = 0;
            }
            let block = self.buffer;
            self.process_block(&block);
            self.buffer_len = 0;
        }
        for b in &mut self.buffer[self.buffer_len..56] {
            *b = 0;
        }
        self.buffer[56..64].copy_from_slice(&bit_len.to_be_bytes());
        let block = self.buffer;
        self.process_block(&block);

        let mut out = [0u8; 20];
        for (i, v) in self.state.iter().enumerate() {
            out[i * 4..i * 4 + 4].copy_from_slice(&v.to_be_bytes());
        }
        out
    }

    fn process_block(&mut self, chunk: &[u8]) {
        debug_assert_eq!(chunk.len(), 64);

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

        let (mut a, mut b, mut c, mut d, mut e) = (
            self.state[0],
            self.state[1],
            self.state[2],
            self.state[3],
            self.state[4],
        );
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
        self.state[0] = self.state[0].wrapping_add(a);
        self.state[1] = self.state[1].wrapping_add(b);
        self.state[2] = self.state[2].wrapping_add(c);
        self.state[3] = self.state[3].wrapping_add(d);
        self.state[4] = self.state[4].wrapping_add(e);
    }
}

impl Default for Sha1 {
    fn default() -> Self {
        Self::new()
    }
}

fn hex_encode(digest: &[u8; 20]) -> String {
    digest.iter().map(|b| format!("{b:02x}")).collect()
}

/// Tính SHA-1 của dữ liệu và trả về dạng hex thường (40 ký tự).
pub fn sha1_hex(data: &[u8]) -> String {
    let mut hasher = Sha1::new();
    hasher.update(data);
    hex_encode(&hasher.finalize())
}

/// So khớp SHA-1 không phân biệt hoa thường. Chuỗi rỗng coi như "không có hash để kiểm tra".
pub fn verify_sha1(data: &[u8], expected_hex: &str) -> bool {
    let expected = expected_hex.trim();
    expected.is_empty() || sha1_hex(data).eq_ignore_ascii_case(expected)
}

/// Tính SHA-1 của file trên đĩa bằng cách đọc tuần tự theo chunk
/// [`FILE_CHUNK_SIZE`] (64 KiB) — không nạp cả file vào RAM.
///
/// Trả về `None` nếu không mở được file hoặc có lỗi đọc giữa chừng
/// (không bao giờ trả hash của dữ liệu đọc được một phần).
pub fn sha1_file(path: &str) -> Option<String> {
    let mut file = File::open(path).ok()?;
    let mut hasher = Sha1::new();
    let mut buf = vec![0u8; FILE_CHUNK_SIZE];
    loop {
        let n = file.read(&mut buf).ok()?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Some(hex_encode(&hasher.finalize()))
}

/// Kiểm tra SHA-1 của file tại `path` so với `expected_hex` (không phân
/// biệt hoa thường). Chuỗi expected rỗng coi như "không có hash để kiểm
/// tra" (giống [`verify_sha1`]); ngược lại file không đọc được thì `false`.
pub fn verify_file(path: &str, expected_hex: &str) -> bool {
    let expected = expected_hex.trim();
    if expected.is_empty() {
        return true;
    }
    match sha1_file(path) {
        Some(actual) => actual.eq_ignore_ascii_case(expected),
        None => false,
    }
}

fn bytes_from_jarray(env: &mut JNIEnv, input: JByteArray) -> Vec<u8> {
    match env.convert_byte_array(input) {
        Ok(v) => v.iter().map(|b| *b as u8).collect(),
        Err(_) => Vec::new(),
    }
}

fn string_from_jstring(env: &mut JNIEnv, input: &JString) -> String {
    env.get_string(input)
        .map(|s| s.to_string_lossy().into_owned())
        .unwrap_or_default()
}

/// JNI: `NativeCore.sha1Hex(ByteArray): String`
#[no_mangle]
pub extern "system" fn Java_com_ellenjoe_launcher_data_NativeCore_sha1Hex(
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
pub extern "system" fn Java_com_ellenjoe_launcher_data_NativeCore_verifySha1(
    mut env: JNIEnv,
    _class: JClass,
    input: JByteArray,
    expected: JString,
) -> jboolean {
    let data = bytes_from_jarray(&mut env, input);
    let expected_str = string_from_jstring(&mut env, &expected);
    if verify_sha1(&data, &expected_str) {
        JNI_TRUE as jboolean
    } else {
        0
    }
}

/// JNI: `NativeCore.sha1File(String): String` — băm trực tiếp file theo
/// chunk 64 KiB, trả chuỗi rỗng nếu không đọc được file.
#[no_mangle]
pub extern "system" fn Java_com_ellenjoe_launcher_data_NativeCore_sha1File(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jstring {
    let path_str = string_from_jstring(&mut env, &path);
    let hex = sha1_file(&path_str).unwrap_or_default();
    match env.new_string(hex) {
        Ok(s) => s.into_raw(),
        Err(_) => null_mut(),
    }
}

/// JNI: `NativeCore.verifyFile(String, String): Boolean` — kiểm tra SHA-1
/// của file tại `path` (đọc theo chunk 64 KiB) so với `expectedHex`.
#[no_mangle]
pub extern "system" fn Java_com_ellenjoe_launcher_data_NativeCore_verifyFile(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
    expected: JString,
) -> jboolean {
    let path_str = string_from_jstring(&mut env, &path);
    let expected_str = string_from_jstring(&mut env, &expected);
    if verify_file(&path_str, &expected_str) {
        JNI_TRUE as jboolean
    } else {
        0
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::fs;
    use std::path::PathBuf;

    /// Dữ liệu pattern xác định theo công thức cố định (khớp với giá trị
    /// đối chiếu tính bằng hashlib bên ngoài).
    fn pattern_data(len: usize) -> Vec<u8> {
        (0..len).map(|i| ((i * 31 + 7) % 256) as u8).collect()
    }

    fn temp_path(tag: &str) -> PathBuf {
        std::env::temp_dir().join(format!("ejcore_{}_{}.tmp", std::process::id(), tag))
    }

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
        assert!(verify_sha1(
            b"abc",
            "A9993E364706816ABA3E25717850C26C9CD0D89D"
        ));
        assert!(!verify_sha1(
            b"abc",
            "00003e364706816aba3e25717850c26c9cd0d89d"
        ));
        assert!(verify_sha1(b"abc", ""));
    }

    #[test]
    fn boundary_vectors_55_56_64() {
        // 55 byte: padding 0x80 + sẵn 8 byte độ dài vừa đủ một khối.
        // 56 byte: phải tràn sang khối padding thứ hai.
        // 63/64/65 byte: các biên còn lại quanh một khối đầy.
        assert_eq!(
            sha1_hex(&vec![b'a'; 55]),
            "c1c8bbdc22796e28c0e15163d20899b65621d65a"
        );
        assert_eq!(
            sha1_hex(&vec![b'a'; 56]),
            "c2db330f6083854c99d4b5bfb6e8f29f201be699"
        );
        assert_eq!(
            sha1_hex(&vec![b'a'; 63]),
            "03f09f5b158a7a8cdad920bddc29b81c18a551f5"
        );
        assert_eq!(
            sha1_hex(&vec![b'a'; 64]),
            "0098ba824b5c16427bd7a1122a5a442a25ec644d"
        );
        assert_eq!(
            sha1_hex(&vec![b'a'; 65]),
            "11655326c708d70319be2610e8a57d9a5b959d3b"
        );
    }

    #[test]
    fn streaming_in_odd_chunks_matches_one_shot() {
        // Nạp theo các miếng lẻ (kể cả nạp từng byte) phải cho cùng kết
        // quả với nạp một lần, ở mọi độ dài quanh biên khối 64 byte.
        for len in [0usize, 1, 55, 56, 63, 64, 65, 119, 120, 128, 1000] {
            let data = pattern_data(len);
            let expected = sha1_hex(&data);

            let mut byte_by_byte = Sha1::new();
            for b in &data {
                byte_by_byte.update(&[*b]);
            }
            assert_eq!(
                hex_encode(&byte_by_byte.finalize()),
                expected,
                "byte-by-byte at len {len}"
            );

            let mut odd_chunks = Sha1::new();
            let sizes = [1usize, 2, 3, 7, 63, 64, 65, 127];
            let mut offset = 0;
            let mut k = 0;
            while offset < data.len() {
                let take = sizes[k % sizes.len()].min(data.len() - offset);
                odd_chunks.update(&data[offset..offset + take]);
                offset += take;
                k += 1;
            }
            assert_eq!(
                hex_encode(&odd_chunks.finalize()),
                expected,
                "odd chunks at len {len}"
            );
        }
    }

    #[test]
    fn large_input_streaming() {
        // Vector chuẩn FIPS: một triệu chữ 'a' (> 64 KiB rất nhiều lần),
        // nạp theo miếng 8191 byte (không chia hết cho 64).
        let data = vec![b'a'; 1_000_000];
        let mut hasher = Sha1::new();
        for chunk in data.chunks(8191) {
            hasher.update(chunk);
        }
        assert_eq!(
            hex_encode(&hasher.finalize()),
            "34aa973cd4c4daa4f61eeb2bdbad27316534016f"
        );

        // Pattern 100003 byte: 100003 % 65536 = 34467, kiểm chứng phần
        // dư khi đọc file theo chunk 64 KiB.
        assert_eq!(
            sha1_hex(&pattern_data(100_003)),
            "0ca09192aeda656efc642731b881625ca5d98968"
        );
    }

    #[test]
    fn sha1_file_and_verify_file_on_temp_file() {
        let path = temp_path("small");
        fs::write(&path, b"abc").unwrap();
        let path_str = path.to_str().unwrap();
        let actual = sha1_file(path_str);
        let ok_lower = verify_file(path_str, "a9993e364706816aba3e25717850c26c9cd0d89d");
        let ok_upper = verify_file(path_str, "A9993E364706816ABA3E25717850C26C9CD0D89D");
        let ok_wrong = verify_file(path_str, "00003e364706816aba3e25717850c26c9cd0d89d");
        let ok_empty_expected = verify_file(path_str, "");
        let _ = fs::remove_file(&path);

        assert_eq!(
            actual.as_deref(),
            Some("a9993e364706816aba3e25717850c26c9cd0d89d")
        );
        assert!(ok_lower);
        assert!(ok_upper);
        assert!(!ok_wrong);
        assert!(ok_empty_expected);

        // File rỗng: vòng đọc kết thúc ngay lần đọc đầu (0 byte).
        let path = temp_path("empty");
        fs::write(&path, b"").unwrap();
        let actual = sha1_file(path.to_str().unwrap());
        let _ = fs::remove_file(&path);
        assert_eq!(
            actual.as_deref(),
            Some("da39a3ee5e6b4b0d3255bfef95601890afd80709")
        );
    }

    #[test]
    fn sha1_file_large_temp_file_over_64kib() {
        // File lớn hơn chunk 64 KiB: sha1_file phải nối kết quả qua nhiều
        // lần đọc và khớp với hash đối chiếu của cùng dữ liệu pattern.
        let path = temp_path("large");
        fs::write(&path, pattern_data(100_003)).unwrap();
        let path_str = path.to_str().unwrap();
        let actual = sha1_file(path_str);
        let ok = verify_file(path_str, "0ca09192aeda656efc642731b881625ca5d98968");
        let ok_wrong = verify_file(path_str, "a9993e364706816aba3e25717850c26c9cd0d89d");
        let _ = fs::remove_file(&path);

        assert_eq!(
            actual.as_deref(),
            Some("0ca09192aeda656efc642731b881625ca5d98968")
        );
        assert!(ok);
        assert!(!ok_wrong);

        // Một triệu chữ 'a' trong file (kiểm chứng đường đọc chunk lớn).
        let path = temp_path("million_a");
        fs::write(&path, vec![b'a'; 1_000_000]).unwrap();
        let actual = sha1_file(path.to_str().unwrap());
        let _ = fs::remove_file(&path);
        assert_eq!(
            actual.as_deref(),
            Some("34aa973cd4c4daa4f61eeb2bdbad27316534016f")
        );
    }

    #[test]
    fn nonexistent_file() {
        let path = temp_path("does_not_exist");
        let _ = fs::remove_file(&path);
        let path_str = path.to_str().unwrap();

        assert_eq!(sha1_file(path_str), None);
        assert!(!verify_file(
            path_str,
            "a9993e364706816aba3e25717850c26c9cd0d89d"
        ));
        // Expected rỗng vẫn là "không có hash để kiểm tra" như verify_sha1.
        assert!(verify_file(path_str, ""));
    }
}
