// Inti tabrakan dan raycast GodFire. Peta = deretan kotak {x0,x1,y0,y1,z0,z1}.
#include <jni.h>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <vector>
#include "art_key.h"

namespace {
// ---- ChaCha20 dan SHA-256 untuk membuka berkas gambar ----
inline uint32_t rotl(uint32_t v, int n) { return (v << n) | (v >> (32 - n)); }
inline uint32_t rotr(uint32_t v, int n) { return (v >> n) | (v << (32 - n)); }
inline void quarter(uint32_t* x, int a, int b, int c, int d) {
    x[a] += x[b]; x[d] = rotl(x[d] ^ x[a], 16); x[c] += x[d]; x[b] = rotl(x[b] ^ x[c], 12);
    x[a] += x[b]; x[d] = rotl(x[d] ^ x[a], 8); x[c] += x[d]; x[b] = rotl(x[b] ^ x[c], 7);
}
void chacha20(const uint8_t key[32], const uint8_t nonce[12], uint8_t* data, size_t n) {
    uint32_t s[16] = {0x61707865, 0x3320646e, 0x79622d32, 0x6b206574};
    std::memcpy(s + 4, key, 32);
    s[12] = 1;
    std::memcpy(s + 13, nonce, 12);
    for (size_t at = 0; at < n; at += 64, s[12]++) {
        uint32_t x[16];
        std::memcpy(x, s, sizeof x);
        for (int i = 0; i < 10; i++) {
            quarter(x, 0, 4, 8, 12); quarter(x, 1, 5, 9, 13); quarter(x, 2, 6, 10, 14); quarter(x, 3, 7, 11, 15);
            quarter(x, 0, 5, 10, 15); quarter(x, 1, 6, 11, 12); quarter(x, 2, 7, 8, 13); quarter(x, 3, 4, 9, 14);
        }
        for (int i = 0; i < 16; i++) x[i] += s[i];
        const uint8_t* stream = reinterpret_cast<const uint8_t*>(x);
        for (size_t i = 0; i < 64 && at + i < n; i++) data[at + i] ^= stream[i];
    }
}
void sha256(const uint8_t* data, size_t n, uint8_t out[32]) {
    static const uint32_t K[64] = {
        0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,
        0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,
        0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,
        0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2};
    uint32_t h[8] = {0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19};
    std::vector<uint8_t> m(data, data + n);
    m.push_back(0x80);
    while (m.size() % 64 != 56) m.push_back(0);
    for (int i = 7; i >= 0; i--) m.push_back(static_cast<uint8_t>((static_cast<uint64_t>(n) * 8) >> (i * 8)));
    for (size_t at = 0; at < m.size(); at += 64) {
        uint32_t w[64], v[8];
        for (int i = 0; i < 16; i++) w[i] = uint32_t(m[at+4*i]) << 24 | uint32_t(m[at+4*i+1]) << 16 | uint32_t(m[at+4*i+2]) << 8 | m[at+4*i+3];
        for (int i = 16; i < 64; i++) w[i] = w[i-16] + (rotr(w[i-15],7) ^ rotr(w[i-15],18) ^ (w[i-15] >> 3)) + w[i-7] + (rotr(w[i-2],17) ^ rotr(w[i-2],19) ^ (w[i-2] >> 10));
        std::memcpy(v, h, sizeof v);
        for (int i = 0; i < 64; i++) {
            const uint32_t t1 = v[7] + (rotr(v[4],6) ^ rotr(v[4],11) ^ rotr(v[4],25)) + ((v[4] & v[5]) ^ (~v[4] & v[6])) + K[i] + w[i];
            const uint32_t t2 = (rotr(v[0],2) ^ rotr(v[0],13) ^ rotr(v[0],22)) + ((v[0] & v[1]) ^ (v[0] & v[2]) ^ (v[1] & v[2]));
            std::memmove(v + 1, v, 7 * sizeof(uint32_t));
            v[4] += t1; v[0] = t1 + t2;
        }
        for (int i = 0; i < 8; i++) h[i] += v[i];
    }
    for (int i = 0; i < 32; i++) out[i] = static_cast<uint8_t>(h[i / 4] >> (24 - 8 * (i % 4)));
}

constexpr float kRadius = .42f, kHeight = 1.8f, kFar = 1e9f;

float slab(const float* b, const float o[3], const float d[3]) {
    float t0 = 0, t1 = kFar;
    for (int i = 0; i < 3; i++) {
        const float lo = b[i * 2], hi = b[i * 2 + 1];
        if (std::fabs(d[i]) < 1e-7f) {
            if (o[i] < lo || o[i] > hi) return kFar;
            continue;
        }
        float a = (lo - o[i]) / d[i], c = (hi - o[i]) / d[i];
        if (a > c) { float t = a; a = c; c = t; }
        if (a > t0) t0 = a;
        if (c < t1) t1 = c;
        if (t0 > t1) return kFar;
    }
    return t0;
}
inline bool under(const float* b, float x, float z) {
    return x + kRadius > b[0] && x - kRadius < b[1] && z + kRadius > b[4] && z - kRadius < b[5];
}
}

extern "C" {

JNIEXPORT jbyteArray JNICALL Java_com_godfire_game_Art_nOpen(JNIEnv* env, jclass, jbyteArray locked) {
    const jsize total = env->GetArrayLength(locked);
    if (total < 16) return nullptr;
    std::vector<uint8_t> buf(total);
    env->GetByteArrayRegion(locked, 0, total, reinterpret_cast<jbyte*>(buf.data()));
    if (std::memcmp(buf.data(), "GFA1", 4) != 0) return nullptr;
    uint8_t key[32], hash[32];
    for (int i = 0; i < 32; i++) key[i] = static_cast<uint8_t>(kKeyA[i] ^ kKeyB[(i * 7) % 32]);
    chacha20(key, buf.data() + 4, buf.data() + 16, total - 16);
    std::memset(key, 0, sizeof key);
    sha256(buf.data() + 16, total - 16, hash);
    if (std::memcmp(hash, kHash, 32) != 0) return nullptr;  // diubah orang
    jbyteArray out = env->NewByteArray(total - 16);
    if (out) env->SetByteArrayRegion(out, 0, total - 16, reinterpret_cast<const jbyte*>(buf.data() + 16));
    return out;
}

JNIEXPORT jfloat JNICALL Java_com_godfire_game_World_nRay(JNIEnv* env, jclass, jfloatArray boxes,
        jfloat ox, jfloat oy, jfloat oz, jfloat dx, jfloat dy, jfloat dz, jfloat max) {
    const jsize n = env->GetArrayLength(boxes);
    auto* p = static_cast<float*>(env->GetPrimitiveArrayCritical(boxes, nullptr));
    const float o[3] = {ox, oy, oz}, d[3] = {dx, dy, dz};
    float best = max;
    if (dy < 0 && -oy / dy < best) best = -oy / dy;
    for (jsize i = 0; i < n; i += 6) {
        const float t = slab(p + i, o, d);
        if (t < best) best = t;
    }
    env->ReleasePrimitiveArrayCritical(boxes, p, JNI_ABORT);
    return best;
}

JNIEXPORT jboolean JNICALL Java_com_godfire_game_World_nBlocked(JNIEnv* env, jclass, jfloatArray boxes,
        jfloat x, jfloat y, jfloat z) {
    const jsize n = env->GetArrayLength(boxes);
    auto* p = static_cast<float*>(env->GetPrimitiveArrayCritical(boxes, nullptr));
    jboolean hit = JNI_FALSE;
    for (jsize i = 0; i < n && !hit; i += 6) {
        const float* b = p + i;
        hit = under(b, x, z) && y + kHeight > b[2] && y + .45f < b[3];
    }
    env->ReleasePrimitiveArrayCritical(boxes, p, JNI_ABORT);
    return hit;
}

JNIEXPORT jfloat JNICALL Java_com_godfire_game_World_nGround(JNIEnv* env, jclass, jfloatArray boxes,
        jfloat x, jfloat y, jfloat z) {
    const jsize n = env->GetArrayLength(boxes);
    auto* p = static_cast<float*>(env->GetPrimitiveArrayCritical(boxes, nullptr));
    float ground = 0;
    for (jsize i = 0; i < n; i += 6) {
        const float* b = p + i;
        if (under(b, x, z) && b[3] <= y + .46f && b[3] > ground) ground = b[3];
    }
    env->ReleasePrimitiveArrayCritical(boxes, p, JNI_ABORT);
    return ground;
}

}
