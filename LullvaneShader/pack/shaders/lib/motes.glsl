#ifndef AE_MOTES
#define AE_MOTES 1
/*  World-anchored atmosphere motes, drawn by the shader so the server never has to spawn
    CLOUD / ASH carpets: petals, glowcap spores, fireflies, ash, snow, embers, pollen, wisps,
    and the simulated grove rain.  Six depth slices along the view ray, one hashed cell each.      */

struct MoteType { vec3 color; float size; float emissive; vec3 drift; float wobble; float blink; };

MoteType moteType(int k) {
    MoteType m;
    m.drift = vec3(0.0); m.wobble = 0.3; m.blink = 0.0; m.emissive = 0.0;
    if (k == 0)      { m.color = vec3(1.00, 0.62, 0.78); m.size = 0.055; m.drift = vec3(0.55, -0.35, 0.25); m.wobble = 0.8; }   // petals
    else if (k == 1) { m.color = vec3(0.30, 0.95, 1.00); m.size = 0.030; m.drift = vec3(0.05, 0.12, 0.03); m.emissive = 3.0; m.wobble = 0.5; } // spores
    else if (k == 2) { m.color = vec3(0.85, 1.00, 0.35); m.size = 0.034; m.drift = vec3(0.08, 0.03, -0.05); m.emissive = 5.0; m.wobble = 1.2; m.blink = 1.0; } // fireflies
    else if (k == 3) { m.color = vec3(0.55, 0.52, 0.50); m.size = 0.030; m.drift = vec3(0.35, -0.12, 0.10); m.wobble = 0.6; }  // ash / dust
    else if (k == 4) { m.color = vec3(0.95, 0.97, 1.00); m.size = 0.038; m.drift = vec3(0.20, -0.90, 0.12); m.wobble = 0.5; }  // snow
    else if (k == 5) { m.color = vec3(1.00, 0.45, 0.12); m.size = 0.022; m.drift = vec3(0.10, 0.80, 0.05); m.emissive = 6.0; m.wobble = 0.9; m.blink = 0.5; } // embers
    else if (k == 6) { m.color = vec3(1.00, 0.88, 0.45); m.size = 0.020; m.drift = vec3(0.25, -0.05, 0.15); m.wobble = 0.7; } // pollen / stage dust
    else             { m.color = vec3(0.70, 0.62, 1.00); m.size = 0.035; m.drift = vec3(0.06, 0.04, 0.02); m.emissive = 0.9; m.wobble = 1.5; m.blink = 0.3; } // wisps
    return m;
}

/* returns rgb to add (already lit / emissive) and a coverage for the lit, non-emissive motes */
vec4 drawMotes(vec3 dirW, float sceneDist, Scene s, float lmSkyEye) {
    float amount[8];
    float night = nightFactor(), dusk = duskFactor(), day = dayFactor();
    amount[0] = s.motesA.x * (0.3 + 0.7 * day);
    amount[1] = s.motesA.y * (0.35 + 0.65 * night);
    amount[2] = s.motesA.z * saturate(night + dusk * 0.8);
    amount[3] = s.motesA.w;
    amount[4] = max(s.motesB.x, s.snowSim);
    amount[5] = s.motesB.y;
    amount[6] = s.motesB.z * (0.4 + 0.6 * day);
    amount[7] = s.motesB.w * (0.3 + 0.7 * night);

    vec3 litAmb = ambientSky(s) * 0.9 + directIrradiance(s) * 0.45 * lmSkyEye + vec3(0.02);
    vec3 add = vec3(0.0);
    float cover = 0.0;
    float t = frameTimeCounter;
    float wind = 0.4 + s.wind;

    for (int i = 0; i < 6; i++) {
        float d = 1.4 * pow(1.72, float(i));
        if (d > sceneDist) break;
        vec3 p = cameraPosition + dirW * d;
        float cs = 0.9 + d * 0.16;
        for (int k = 0; k < 8; k++) {
            float a = amount[k] * MOTE_DENSITY;
            if (a < 0.01) continue;
            MoteType m = moteType(k);
            vec3 motion = m.drift * t * (k == 4 ? 1.0 : wind);
            vec3 q = (p - motion) / cs;
            vec3 cell = floor(q);
            vec3 h = hash33(cell + float(k) * 17.31 + float(i) * 3.7);
            if (h.x > a * 0.55) continue;
            vec3 local = 0.15 + 0.7 * hash33(cell * 1.7 + float(k));
            local += m.wobble * 0.12 * vec3(sin(t * 1.3 + h.y * 30.0), sin(t * 0.9 + h.z * 30.0), cos(t * 1.1 + h.x * 30.0));
            vec3 c = (cell + local) * cs + motion;
            vec3 rel = c - cameraPosition;
            float along = dot(rel, dirW);
            if (along <= 0.2 || along > sceneDist) continue;
            float r = length(rel - dirW * along);
            float size = m.size * (0.7 + 0.6 * h.y) * (1.0 + along * 0.015);
            float f = 1.0 - smoothstep(size * 0.25, size, r);
            if (f <= 0.0) continue;
            if (m.blink > 0.0) f *= mix(1.0, saturate(sin(t * (1.5 + h.z * 2.0) + h.y * 40.0) * 1.6 - 0.2), m.blink);
            f *= (1.0 - smoothstep(sceneDist - 0.5, sceneDist, along)) * smoothstep(0.8, 3.0, along);
            if (m.emissive > 0.0) add += m.color * m.emissive * f * s.glow;
            else { add += m.color * litAmb * f; cover += f; }
        }
    }
    /* simulated grove rain: thin falling streaks */
    float rain = s.rainSim;
    if (rain > 0.01) {
        for (int i = 1; i < 5; i++) {
            float d = 1.4 * pow(1.72, float(i));
            if (d > sceneDist) break;
            vec3 p = cameraPosition + dirW * d;
            vec3 q = vec3(p.x * 2.0, p.y * 0.25 + t * 3.2, p.z * 2.0);
            vec3 cell = floor(q);
            vec3 h = hash33(cell + float(i) * 9.1);
            if (h.x > rain * 0.6) continue;
            vec2 off = (fract(q.xz) - (0.2 + 0.6 * h.yz)) / 2.0;
            float r = length(off - dirW.xz * 0.0);
            float f = (1.0 - smoothstep(0.003, 0.012, r)) * smoothstep(0.0, 0.3, fract(q.y)) * 0.6;
            add += litAmb * 0.7 * f;
            cover += f * 0.35;
        }
    }
    return vec4(add, saturate(cover));
}

#endif
