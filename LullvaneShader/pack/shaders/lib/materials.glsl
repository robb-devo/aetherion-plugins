#ifndef AE_MATERIALS
#define AE_MATERIALS 1
/*  Material IDs (block.properties / item.properties / entity.properties).
    IDs < 256 are also what the colored-light voxel grid stores.                                  */

#define M_DEFAULT        0
#define M_LEAVES         1
#define M_PLANT          2   // anchored at the bottom (grass, flowers, crops)
#define M_PLANT_FREE     3   // upper halves, hanging plants: whole quad sways
#define M_VINE           4
#define M_CHERRY_LEAVES  5
#define M_WATER          8
#define M_LAVA           9
#define M_ICE           10
#define M_ICE_SOLID     11
#define M_SNOW          12
#define M_SAND          13
#define M_METAL         14
#define M_COPPER        15
#define M_VOIDSTONE     16   // obsidian, black concrete, polished blackstone — the World Eater body
#define M_POLISHED      17
#define M_SLIME         19
#define M_GLASS_STAINED 20   // 20..35 dye order
#define M_PANE_STAINED  36   // 36..51 dye order
#define M_GLASS         52
#define M_TINTED        53
#define M_PORTAL        54
#define M_EMIT_FIRE     60
#define M_EMIT_SOUL     61
#define M_GLOWSTONE     62
#define M_SHROOMLIGHT   63
#define M_SEA_LANTERN   64
#define M_FROG_OCHRE    65
#define M_FROG_VERDANT  66
#define M_FROG_PEARL    67
#define M_MAGMA         68
#define M_END_ROD       69
#define M_BEACON        70
#define M_AMETHYST      71
#define M_AMETHYST_BUD  72
#define M_GLOW_LICHEN   73
#define M_GLOW_BERRY    74
#define M_REDSTONE      75
#define M_JACK          76
#define M_CANDLE        77
#define M_ANCHOR        78
#define M_END_PORTAL    80
#define M_SCULK         81
#define M_CRYING        82
#define M_CONDUIT       83
#define M_COPPER_BULB   84
#define M_LIGHT_BLOCK   85
#define M_FURNACE       86
#define M_ENCHANT       87
#define M_SEA_PICKLE    88
/* surface classes (integrated materials: generated normals + specular, no resource pack needed) */
#define M_STONE        100   // natural and cut stone, deepslate, tuff, blackstone, end stone, purpur
#define M_PLANKS       101   // planks, stripped logs
#define M_LOG          102
#define M_ORE          103   // ores: the gem / metal specks shine (and glow with GLOWING_ORES)
#define M_GEM          104   // diamond, emerald, lapis, redstone blocks
#define M_GLAZED       105
#define M_CONCRETE     106
#define M_TERRACOTTA   107
#define M_BRICK        108
#define M_DIRT         109   // dirt, grass, mud, gravel, sand-like soils
#define M_WOOL         110
/* runtime-only ids (never in block.properties) */
#define M_DISPLAY_LIGHT 90   // full-bright BlockDisplay injected into the light grid
#define M_HAND          91
#define M_ENTITY        92
#define M_PARTICLE      93
#define M_BEAM          94

#define E_BLOCK_DISPLAY 1001
#define E_ITEM_DISPLAY  1002
#define E_TEXT_DISPLAY  1003
#define E_LIGHTNING     1004
#define E_GLOW_FRAME    1005
#define E_XP_ORB        1006
#define E_END_CRYSTAL   1007
#define E_PLAYER        1008
#define E_GLOWING_MOB   1009
#define E_INTERACTION   1010

/* colortex2.a flags */
#define F_HAND     1
#define F_ENTITY   2
#define F_DISPLAY  4
#define F_NOSHADOW 8
#define F_UI       16

bool isStainedGlass(int id) { return id >= M_GLASS_STAINED && id <= M_PANE_STAINED + 15; }
bool isGlass(int id)        { return (id >= M_GLASS_STAINED && id <= M_TINTED) || id == M_SLIME; }
bool isEmitter(int id)      { return (id >= M_EMIT_FIRE && id <= M_SEA_PICKLE) || id == M_LAVA; }
bool isFoliage(int id)      { return id >= M_LEAVES && id <= M_CHERRY_LEAVES; }
bool isSolidClass(int id)   { return id >= M_STONE && id <= M_WOOL; }

/* the 16 dyes, vivid sRGB — glass tint and glass light colour */
vec3 dyeColor(int d) {
    if (d == 0)  return vec3(0.96, 0.96, 0.98);  // white
    if (d == 1)  return vec3(1.00, 0.52, 0.12);  // orange
    if (d == 2)  return vec3(0.88, 0.30, 0.86);  // magenta
    if (d == 3)  return vec3(0.34, 0.72, 1.00);  // light blue
    if (d == 4)  return vec3(1.00, 0.88, 0.22);  // yellow
    if (d == 5)  return vec3(0.52, 0.95, 0.20);  // lime
    if (d == 6)  return vec3(1.00, 0.55, 0.72);  // pink
    if (d == 7)  return vec3(0.34, 0.36, 0.40);  // gray
    if (d == 8)  return vec3(0.66, 0.66, 0.70);  // light gray
    if (d == 9)  return vec3(0.12, 0.70, 0.76);  // cyan
    if (d == 10) return vec3(0.58, 0.22, 0.95);  // purple
    if (d == 11) return vec3(0.20, 0.30, 0.98);  // blue
    if (d == 12) return vec3(0.52, 0.33, 0.18);  // brown
    if (d == 13) return vec3(0.34, 0.52, 0.14);  // green
    if (d == 14) return vec3(0.95, 0.14, 0.12);  // red
    return vec3(0.10, 0.09, 0.12);               // black
}
int glassDye(int id) { return id >= M_PANE_STAINED ? id - M_PANE_STAINED : id - M_GLASS_STAINED; }

/* emitter light colour (linear) and vanilla light level / 15 */
vec4 emitterLight(int id) {
    if (id == M_EMIT_FIRE)    return vec4(1.00, 0.52, 0.20, 0.93);
    if (id == M_EMIT_SOUL)    return vec4(0.22, 0.80, 1.00, 0.67);
    if (id == M_GLOWSTONE)    return vec4(1.00, 0.72, 0.36, 1.00);
    if (id == M_SHROOMLIGHT)  return vec4(1.00, 0.50, 0.22, 1.00);
    if (id == M_SEA_LANTERN)  return vec4(0.50, 0.88, 1.00, 1.00);
    if (id == M_FROG_OCHRE)   return vec4(1.00, 0.74, 0.30, 1.00);
    if (id == M_FROG_VERDANT) return vec4(0.48, 1.00, 0.50, 1.00);
    if (id == M_FROG_PEARL)   return vec4(1.00, 0.56, 0.95, 1.00);
    if (id == M_MAGMA)        return vec4(1.00, 0.30, 0.08, 0.45);
    if (id == M_LAVA)         return vec4(1.00, 0.42, 0.10, 1.00);
    if (id == M_END_ROD)      return vec4(0.92, 0.84, 1.00, 0.93);
    if (id == M_BEACON)       return vec4(0.60, 0.95, 1.00, 1.00);
    if (id == M_AMETHYST)     return vec4(0.70, 0.40, 1.00, 0.20);
    if (id == M_AMETHYST_BUD) return vec4(0.74, 0.44, 1.00, 0.33);
    if (id == M_GLOW_LICHEN)  return vec4(0.55, 1.00, 0.80, 0.47);
    if (id == M_GLOW_BERRY)   return vec4(1.00, 0.72, 0.30, 0.93);
    if (id == M_REDSTONE)     return vec4(1.00, 0.14, 0.06, 0.60);
    if (id == M_JACK)         return vec4(1.00, 0.58, 0.18, 1.00);
    if (id == M_CANDLE)       return vec4(1.00, 0.58, 0.28, 0.60);
    if (id == M_ANCHOR)       return vec4(0.62, 0.28, 1.00, 1.00);
    if (id == M_PORTAL)       return vec4(0.60, 0.22, 1.00, 0.73);
    if (id == M_END_PORTAL)   return vec4(0.28, 0.90, 0.80, 1.00);
    if (id == M_SCULK)        return vec4(0.10, 0.62, 0.72, 0.25);
    if (id == M_CRYING)       return vec4(0.62, 0.20, 1.00, 0.67);
    if (id == M_CONDUIT)      return vec4(0.45, 0.88, 1.00, 1.00);
    if (id == M_COPPER_BULB)  return vec4(1.00, 0.66, 0.40, 1.00);
    if (id == M_LIGHT_BLOCK)  return vec4(1.00, 0.86, 0.68, 1.00);
    if (id == M_FURNACE)      return vec4(1.00, 0.48, 0.18, 0.87);
    if (id == M_ENCHANT)      return vec4(0.70, 0.55, 1.00, 0.47);
    if (id == M_SEA_PICKLE)   return vec4(0.55, 1.00, 0.70, 0.40);
    return vec4(0.0);
}

/* How much of a texel glows. srgb = texture colour (sRGB). */
float emissionMask(int id, vec3 srgb) {
    float v = max3(srgb), l = luma(srgb), s = saturation(srgb);
    float fire = smoothstep(0.55, 0.85, v) * smoothstep(0.12, 0.45, srgb.r - srgb.b);
    if (id == M_EMIT_FIRE || id == M_FURNACE || id == M_GLOW_BERRY || id == M_JACK)
        return max(fire, smoothstep(0.82, 0.96, l));
    if (id == M_EMIT_SOUL)    return smoothstep(0.45, 0.80, v) * smoothstep(0.05, 0.35, 0.5 * (srgb.g + srgb.b) - srgb.r);
    if (id == M_GLOWSTONE)    return smoothstep(0.30, 0.80, l);
    if (id == M_SHROOMLIGHT)  return 0.35 + 0.65 * smoothstep(0.45, 0.90, l);
    if (id == M_SEA_LANTERN)  return 0.55 + 0.45 * smoothstep(0.50, 0.95, l);
    if (id >= M_FROG_OCHRE && id <= M_FROG_PEARL) return 0.50 + 0.50 * smoothstep(0.40, 0.95, l);
    if (id == M_MAGMA)        return smoothstep(0.40, 0.75, v) * smoothstep(0.25, 0.55, srgb.r - srgb.b);
    if (id == M_LAVA)         return 0.75 + 0.25 * l;
    if (id == M_END_ROD)      return smoothstep(0.70, 0.95, l);
    if (id == M_BEACON)       return smoothstep(0.60, 0.90, l);
    if (id == M_AMETHYST)     return 0.12 * smoothstep(0.45, 0.85, l);
    if (id == M_AMETHYST_BUD) return 0.55 * smoothstep(0.35, 0.80, l);
    if (id == M_GLOW_LICHEN)  return 0.70 * smoothstep(0.40, 0.80, l);
    if (id == M_REDSTONE)     return smoothstep(0.40, 0.80, srgb.r) * smoothstep(0.20, 0.45, srgb.r - srgb.g);
    if (id == M_ANCHOR)       return smoothstep(0.45, 0.85, v) * smoothstep(0.30, 0.70, s);
    if (id == M_PORTAL)       return 1.0;
    if (id == M_END_PORTAL)   return 1.0;
    if (id == M_SCULK)        return smoothstep(0.30, 0.55, srgb.g + srgb.b - 2.0 * srgb.r) * 0.8;
    if (id == M_CRYING)       return smoothstep(0.30, 0.65, v) * smoothstep(0.35, 0.75, s);
    if (id == M_CONDUIT)      return 0.6;
    if (id == M_COPPER_BULB)  return smoothstep(0.60, 0.90, l);
    if (id == M_SEA_PICKLE)   return 0.40 * smoothstep(0.4, 0.8, l);
    return 0.0;
}

/* HDR multiplier per emitter family (before EMISSION_STRENGTH and scene glow) */
float emissionPower(int id) {
    if (id == M_EMIT_FIRE || id == M_JACK || id == M_FURNACE) return 7.0;
    if (id == M_EMIT_SOUL)   return 6.0;
    if (id == M_END_ROD)     return 8.0;
    if (id == M_BEACON)      return 10.0;
    if (id == M_LAVA)        return 5.0;
    if (id == M_MAGMA)       return 4.0;
    if (id == M_REDSTONE)    return 4.0;
    if (id == M_AMETHYST || id == M_AMETHYST_BUD) return 3.5;
    if (id == M_GLOW_LICHEN || id == M_SCULK) return 2.5;
    if (id == M_PORTAL || id == M_END_PORTAL) return 3.0;
    return 4.5;
}

/* base surface response: x = smoothness, y = metalness, z = subsurface (class only, no texture) */
vec3 surfaceOf(int id) {
    if (id == M_LEAVES || id == M_CHERRY_LEAVES) return vec3(0.15, 0.0, 0.75);
    if (id == M_PLANT || id == M_PLANT_FREE || id == M_VINE) return vec3(0.10, 0.0, 0.55);
    if (id == M_ICE_SOLID)  return vec3(0.88, 0.0, 0.10);
    if (id == M_SNOW)       return vec3(0.30, 0.0, 0.35);
    if (id == M_METAL)      return vec3(0.72, 1.0, 0.0);
    if (id == M_COPPER)     return vec3(0.55, 0.8, 0.0);
    if (id == M_VOIDSTONE)  return vec3(0.78, 0.0, 0.0);
    if (id == M_POLISHED)   return vec3(0.50, 0.0, 0.0);
    if (id == M_AMETHYST || id == M_AMETHYST_BUD) return vec3(0.70, 0.0, 0.15);
    if (id == M_SEA_LANTERN || (id >= M_FROG_OCHRE && id <= M_FROG_PEARL)) return vec3(0.35, 0.0, 0.40);
    if (id == M_STONE)      return vec3(0.22, 0.0, 0.0);
    if (id == M_PLANKS)     return vec3(0.30, 0.0, 0.0);
    if (id == M_LOG)        return vec3(0.10, 0.0, 0.0);
    if (id == M_ORE)        return vec3(0.20, 0.0, 0.0);
    if (id == M_GEM)        return vec3(0.86, 0.0, 0.0);
    if (id == M_GLAZED)     return vec3(0.80, 0.0, 0.0);
    if (id == M_CONCRETE)   return vec3(0.46, 0.0, 0.0);
    if (id == M_TERRACOTTA) return vec3(0.28, 0.0, 0.0);
    if (id == M_BRICK)      return vec3(0.26, 0.0, 0.0);
    if (id == M_SAND)       return vec3(0.06, 0.0, 0.0);
    if (id == M_SLIME)      return vec3(0.80, 0.0, 0.30);
    return vec3(0.0);
}

/* the same, refined per texel from the texture's own colour (srgb): bright specks of stone are glossier, the
   gem pixels of an ore shine, oxidised copper loses its metal, grass and wool stay matte                       */
vec3 surfaceAt(int id, vec3 srgb) {
    vec3 r = surfaceOf(id);
    float l = luma(srgb), sat = saturation(srgb);
    if (id == M_STONE || id == M_BRICK || id == M_TERRACOTTA) r.x *= 0.55 + 0.9 * l;
    else if (id == M_PLANKS) r.x *= 0.70 + 0.6 * l;
    else if (id == M_POLISHED || id == M_VOIDSTONE) r.x *= 0.85 + 0.3 * l;
    else if (id == M_METAL) { r.x *= 0.75 + 0.35 * l; r.y = smoothstep(0.08, 0.30, l); }
    else if (id == M_COPPER) {
        float patina = smoothstep(0.05, 0.25, srgb.g - srgb.r);      /* green-blue oxide is stone, not metal */
        r.y *= 1.0 - patina;
        r.x = mix(r.x * (0.8 + 0.4 * l), 0.25, patina);
    } else if (id == M_ORE) {
        float gem = smoothstep(0.18, 0.40, sat) * smoothstep(0.15, 0.45, l);
        r.x = mix(r.x * (0.6 + 0.8 * l), 0.92, gem);
        r.y = gem * smoothstep(0.10, 0.30, srgb.r - srgb.b) * 0.7;   /* gold / copper / iron specks are metal */
    } else if (id == M_GEM) r.x *= 0.85 + 0.2 * l;
    return vec3(saturate(r.x), saturate(r.y), r.z);
}

/* ore specks (texels) that may glow with GLOWING_ORES: saturated, bright pixels of an ore block */
float oreGlow(vec3 srgb) {
    return smoothstep(0.25, 0.55, saturation(srgb)) * smoothstep(0.25, 0.6, max3(srgb));
}

#endif
