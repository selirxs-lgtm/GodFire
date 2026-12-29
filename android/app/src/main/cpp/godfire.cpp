// Inti tabrakan dan raycast GodFire. Peta = deretan kotak {x0,x1,y0,y1,z0,z1}.
#include <jni.h>
#include <cmath>

namespace {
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
