#ifndef AE_POST
#define AE_POST 1
/*  Exposure, tonemapping and the per-district grades.                                             */

float sceneExposure(Scene s) {
    float skyEye = float(eyeBrightnessSmooth.y) / 240.0;
    float blkEye = float(eyeBrightnessSmooth.x) / 240.0;
    #ifdef AE_NO_SUN
        float outdoor = 0.12;
    #else
        float e0 = sunElevation();
        /* the eye stays on daylight until the sun is down: golden hour and sunset keep their mood (darker and
           warmer than noon), and only the blue hour after it opens the eye toward night */
        float tw = smoothstep(-0.22, 0.02, e0);
        float skyL = 0.030 * NIGHT_BRIGHTNESS * pow(2.6 / (0.030 * NIGHT_BRIGHTNESS), tw);   /* even steps for the eye */
        /* a sun that is up but lower (mornings, afternoons) gives less light: the eye opens up a little so they
           stay bright; not in the last minutes before sunset, which may get dark and golden */
        skyL *= mix(1.0, mix(0.45, 1.0, smoothstep(0.05, 0.75, e0)), smoothstep(0.08, 0.30, e0));
        float outdoor = skyL * mix(0.10, 1.0, pow(skyEye, 1.6)) * mix(1.0, 0.55, rainStrength);
    #endif
    #if AE_WORLD == 6
        outdoor = 0.05;
    #endif
    /* lamp-lit rooms and caves keep their contrast: bright pools around the lights, darker corners; under the
       open sky a lamp nearby does not darken the night sky as much */
    float indoor = mix(1.0, 0.55, skyEye) * pow(blkEye, 2.2) + 0.012 * s.cave;
    float lum = outdoor + indoor + 0.004;
    /* partial adaptation: nights and caves stay darker than noon, but readable */
    /* out in the open by day the picture is keyed brighter (clear, sunny days); nights, caves and rooms keep theirs */
    #ifdef AE_NO_SUN
        float key = 0.62;
    #else
        float key = mix(0.62, 1.10, tw * pow(skyEye, 1.6));
    #endif
    float e = key * pow(2.6 / lum, 0.58) / 2.6;
    e = clamp(e, 0.18, 3.2);
    return e * exp2(EXPOSURE);
}

/* Narkowicz ACES fit and its inverse */
vec3 acesFit(vec3 x) { return saturate((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14)); }
float acesInv(float y) {
    y = clamp(y, 0.0, 0.99);
    float a = 2.51 - 2.43 * y, b = 0.03 - 0.59 * y, c = -0.14 * y;
    return (-b + sqrt(max(b * b - 4.0 * a * c, 0.0))) / (2.0 * a);
}

vec3 tonemap(vec3 x, float telegraphSafe) {
    #if TONEMAP == 1
        return acesFit(x);
    #elif TONEMAP == 2
        float l = luma(x);
        return x / (1.0 + l);
    #else
        /* Aetherion filmic: ACES shoulder, but saturated highlights keep their hue (red commit
           shadows stay red, gold openings stay gold, glowcaps stay cyan) */
        vec3 per = acesFit(x);
        float m = max3(x);
        vec3 hue = x / max(m, 1e-6);
        vec3 keep = hue * acesFit(vec3(m)).r;
        float s = saturation(x);
        float k = mix(0.45, 0.85, telegraphSafe) * smoothstep(0.15, 0.7, s);
        return mix(per, keep, k);
    #endif
}

vec3 uiToHdr(vec3 srgb, float exposure) {
    vec3 lin = toLinear(srgb);
    return vec3(acesInv(lin.r), acesInv(lin.g), acesInv(lin.b)) / exposure;
}

vec3 grade(vec3 c, Scene s) {
    float g = GRADING_STRENGTH;
    vec3 gain = mix(vec3(1.0), s.gain, g);
    vec3 lift = s.lift * g;
    c = c * gain + lift * (1.0 - c);
    float l = luma(c);
    c = mix(vec3(l), c, mix(1.0, s.sat, g) * SATURATION);
    /* contrast around display mid-grey, in perceptual space */
    vec3 p = pow(max(c, 0.0), vec3(1.0 / 2.2));
    p = (p - 0.42) * mix(1.0, s.contrast, g) + 0.42;
    return pow(max(p, 0.0), vec3(2.2));
}

#endif
