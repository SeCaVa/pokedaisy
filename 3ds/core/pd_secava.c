// SeCaVa's Spanish translations (pd_secava.h). The descriptor's format is the app's SeCaVaGba.kt (format 0x101):
// +0x00 "SeCaVa-PokeDaisy", +0x10 u32 format, +0x14 the English hack's SHA-1, +0x28 the version, +0x38 u16 tables,
// u16 overrides; +0x40 16-byte tables, then 32-byte overrides.
#include "pd_secava.h"

#include "pd_game.h"
#include "pd_tables.h"

#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define MAGIC "SeCaVa-PokeDaisy"
#define FORMAT 0x101
#define HEADER 0x40
#define TABLE 16
#define OVERRIDE 32
#define MAX_TABLES 32
#define MAX_OVERRIDES 32
#define LONGEST (HEADER + MAX_TABLES * TABLE + MAX_OVERRIDES * OVERRIDE)

enum { K_SPECIES = 1, K_MOVES, K_ITEMS, K_NATURES, K_MAPSECS };

struct table { int kind, flags, nameOff, maxLen; uint32_t addr; int stride, count, first, idOff; };

static struct {
    bool active;
    char base[41];
    int tables;
    struct table t[MAX_TABLES];
    uint32_t itemDescsBase, itemDescsNextBase; // 0 = not moved
    // The rest of a build's moved fields (Emerald Rogue's, built from the hack's source), by the app's names.
    int overrides;
    struct { char name[25]; uint32_t value; } o[MAX_OVERRIDES];
} d;

static uint32_t u16(const uint8_t* b) { return (uint32_t) b[0] | ((uint32_t) b[1] << 8); }
static uint32_t u32(const uint8_t* b) { return u16(b) | (u16(b + 2) << 16); }

static bool parse(const uint8_t* b, size_t len) {
    memset(&d, 0, sizeof d);
    if (len < HEADER || memcmp(b, MAGIC, 16) || u32(b + 0x10) != FORMAT) return false;
    int n = (int) u16(b + 0x38), m = (int) u16(b + 0x3A);
    if (n < 1 || n > MAX_TABLES || m > MAX_OVERRIDES || (size_t) (HEADER + n * TABLE + m * OVERRIDE) > len) return false;
    for (int i = 0; i < 20; i++) snprintf(d.base + 2 * i, 3, "%02x", b[0x14 + i]);
    for (int i = 0; i < n; i++) {
        const uint8_t* e = b + HEADER + i * TABLE;
        struct table* t = &d.t[i];
        t->kind = e[0]; t->flags = e[1]; t->nameOff = e[2]; t->maxLen = e[3];
        t->addr = u32(e + 4); t->stride = (int) u16(e + 8); t->count = (int) u16(e + 10); t->first = (int) u16(e + 12);
        t->idOff = e[14] == 0xFF ? -1 : e[14];
        if (t->addr < 0x08000000u || t->addr >= 0x0A000000u || !t->stride || !t->maxLen) return false;
    }
    d.tables = n;
    for (int i = 0; i < m; i++) {
        const uint8_t* o = b + HEADER + n * TABLE + i * OVERRIDE;
        char name[25];
        memcpy(name, o, 24);
        name[24] = 0;
        if (!strcmp(name, "itemDescs.base")) d.itemDescsBase = u32(o + 24);
        else if (!strcmp(name, "itemDescs.next.base")) d.itemDescsNextBase = u32(o + 24);
        else { memcpy(d.o[d.overrides].name, name, 25); d.o[d.overrides++].value = u32(o + 24); }
    }
    d.active = true;
    return true;
}

static int hex(char c) { return c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'f' ? c - 'a' + 10 : c - 'A' + 10; }

static const char* published(const char* sha1) {
    for (const struct pd_secava_published* p = pd_secava_published; p->sha1; p++)
        if (!strcmp(p->sha1, sha1)) return p->descriptor;
    return NULL;
}

const char* pd_secava_base(const char* sha1) {
    const char* h = sha1 && sha1[0] ? published(sha1) : NULL;
    if (!h) return NULL;
    static char base[41];
    for (int i = 0; i < 20; i++) snprintf(base + 2 * i, 3, "%c%c", h[0x28 + 2 * i], h[0x29 + 2 * i]);
    return base;
}

bool pd_secava_identify(struct pd_game* g) {
    d.active = false;
    if (!g->rom || g->romSize < 0x200) return false;
    const char* h = published(g->sha1);
    if (h) {
        static uint8_t b[LONGEST];
        size_t n = strlen(h) / 2;
        if (n > sizeof b) n = sizeof b;
        for (size_t i = 0; i < n; i++) b[i] = (uint8_t) (hex(h[2 * i]) << 4 | hex(h[2 * i + 1]));
        parse(b, n);
    } else {
        // A newer release carries the descriptor: 4-aligned, anywhere in the ROM.
        for (size_t i = 0; i + 16 <= g->romSize; i += 4) {
            if (g->rom[i] != 'S' || memcmp(g->rom + i, MAGIC, 16)) continue;
            size_t left = g->romSize - i;
            if (parse(g->rom + i, left < LONGEST ? left : LONGEST)) break;
        }
    }
    g->secava = d.active;
    if (!d.active) return false;
    snprintf(g->sha1, sizeof g->sha1, "%s", d.base);
    return true;
}

// The ROM's Western charset (the translations' text), to UTF-8.
const char* pd_secava_glyph(uint8_t c) {
    static char one[2];
    static const char* const LATIN[] = {
        "À", "Á", "Â", "Ç", "È", "É", "Ê", "Ë", "Ì", NULL, "Î", "Ï", "Ò", "Ó", "Ô", "Œ", "Ù", "Ú", "Û", "Ñ", "ß",
        "à", "á", NULL, "ç", "è", "é", "ê", "ë", "ì", NULL, "î", "ï", "ò", "ó", "ô", "œ", "ù", "ú", "û", "ñ", "º", "ª",
    };
    if (c >= 0xBB && c <= 0xD4) { one[0] = (char) ('A' + c - 0xBB); one[1] = 0; return one; }
    if (c >= 0xD5 && c <= 0xEE) { one[0] = (char) ('a' + c - 0xD5); one[1] = 0; return one; }
    if (c >= 0xA1 && c <= 0xAA) { one[0] = (char) ('0' + c - 0xA1); one[1] = 0; return one; }
    if (c >= 0x01 && c < 0x01 + (int) (sizeof LATIN / sizeof *LATIN)) return LATIN[c - 1];
    switch (c) {
    case 0x00: return " ";
    case 0x2D: return "&";
    case 0x2E: return "+";
    case 0x35: return "=";
    case 0x36: return ";";
    case 0x51: return "¿";
    case 0x52: return "¡";
    case 0x53: return "PK";
    case 0x54: return "MN";
    case 0x5A: return "Í";
    case 0x5B: return "%";
    case 0x5C: return "(";
    case 0x5D: return ")";
    case 0x68: return "â";
    case 0x6F: return "í";
    case 0xAB: return "!";
    case 0xAC: return "?";
    case 0xAD: return ".";
    case 0xAE: return "-";
    case 0xAF: return "·";
    case 0xB0: return "...";
    case 0xB1: case 0xB2: return "\"";
    case 0xB3: case 0xB4: return "'";
    case 0xB5: return "♂";
    case 0xB6: return "♀";
    case 0xB7: return "$";
    case 0xB8: return ",";
    case 0xB9: return "×";
    case 0xBA: return "/";
    case 0xF0: return ":";
    case 0xF1: return "Ä";
    case 0xF2: return "Ö";
    case 0xF3: return "Ü";
    case 0xF4: return "ä";
    case 0xF5: return "ö";
    case 0xF6: return "ü";
    case 0xFA: case 0xFB: case 0xFE: return " ";
    default: return NULL;
    }
}

// The names and tables of the running translation, freed when the next game is applied.
struct block { struct block* next; size_t used; char data[16384]; };
static struct block* arena;
static void* owned[8];
static int ownedCount;

static void release(void) {
    while (arena) { struct block* b = arena->next; free(arena); arena = b; }
    for (int i = 0; i < ownedCount; i++) free(owned[i]);
    ownedCount = 0;
}

static void* own(void* p) {
    if (p && ownedCount < (int) (sizeof owned / sizeof *owned)) owned[ownedCount++] = p;
    return p;
}

static char* keep(const char* s, size_t n) {
    if (!arena || arena->used + n + 1 > sizeof arena->data) {
        struct block* b = malloc(sizeof *b);
        if (!b) return NULL;
        b->next = arena;
        b->used = 0;
        arena = b;
    }
    char* r = arena->data + arena->used;
    memcpy(r, s, n);
    r[n] = 0;
    arena->used += n + 1;
    return r;
}

// The name at addr (up to max bytes or its 0xFF) as UTF-8, or NULL when it isn't one (no end, not text, no letter).
static const char* name_at(const struct pd_game* g, uint32_t addr, int max) {
    if (addr < 0x08000000u || addr - 0x08000000u >= g->romSize) return NULL;
    const uint8_t* s = g->rom + (addr - 0x08000000u);
    size_t avail = g->romSize - (addr - 0x08000000u);
    char out[96];
    size_t n = 0;
    bool letter = false, ended = false;
    for (int i = 0; i < max && (size_t) i < avail; i++) {
        if (s[i] == 0xFF) { ended = true; break; }
        const char* c = pd_secava_glyph(s[i]);
        if (!c) return NULL;
        size_t l = strlen(c);
        if (n + l + 1 > sizeof out) return NULL;
        if (*c == ' ' && l == 1 && (!n || out[n - 1] == ' ')) continue;
        memcpy(out + n, c, l);
        n += l;
        letter |= (s[i] >= 0xBB && s[i] <= 0xEE) || s[i] < 0x30;
    }
    if (!ended && max > 0 && avail >= (size_t) max) ended = true; // a full-length field
    while (n && out[n - 1] == ' ') n--;
    out[n] = 0;
    if (!ended || !n || !letter) return NULL;
    return keep(out, n);
}

// Hyper Emerald's font moved its glyphs: its 0x03 (the charset's Â) draws Á, which the translation writes there.
#define HYPER_EMERALD "fb949e029125f05960bbf14cd244165f56830d6a"
static void fix_hyper_emerald(char* s) {
    for (; *s; s++)
        if ((unsigned char) s[0] == 0xC3 && (unsigned char) s[1] == 0x82) s[1] = (char) 0x81;
}

// One kind's names by id over the base's (count names, ids past it grow the array).
static const char** names_for(const struct pd_game* g, int kind, const char* const* base, int baseCount, int* count) {
    int top = baseCount;
    for (int k = 0; k < d.tables; k++) {
        const struct table* t = &d.t[k];
        if (t->kind != kind) continue;
        if (t->idOff < 0 && t->first + t->count > top) top = t->first + t->count;
        if (t->idOff >= 0 && t->count > top) top = t->count + 1; // CFRU's gItems: ids up to its length
    }
    const char** out = own(calloc((size_t) top + 1, sizeof *out));
    if (!out) return NULL;
    for (int i = 0; i < baseCount; i++) out[i] = base ? base[i] : NULL;
    for (int k = 0; k < d.tables; k++) {
        const struct table* t = &d.t[k];
        if (t->kind != kind) continue;
        // An id-keyed table (CFRU's gItems) can run into junk records past its end: the first record with an id wins.
        uint8_t* seen = t->idOff >= 0 ? calloc((size_t) top, 1) : NULL;
        for (int i = 0; i < t->count; i++) {
            uint32_t e = t->addr + (uint32_t) (i * t->stride);
            uint32_t off = e - 0x08000000u;
            if (off + (uint32_t) t->nameOff + 8 > g->romSize) break;
            const uint8_t* p = g->rom + off;
            int id = t->idOff >= 0 ? (int) u16(p + t->idOff) : t->first + i;
            if (id <= 0 || id >= top) continue;
            if (seen) { if (seen[id]) continue; seen[id] = 1; }
            const uint8_t* f = p + t->nameOff;
            const char* nm;
            if (t->flags & 1) nm = name_at(g, u32(f), 40);
            else if ((t->flags & 2) && (f[3] == 0x08 || f[3] == 0x09) && !f[4] && !f[5] && !f[6] && !f[7]) nm = name_at(g, u32(f), 40);
            else nm = name_at(g, e + (uint32_t) t->nameOff, t->maxLen);
            if (nm && !strcmp(d.base, HYPER_EMERALD)) fix_hyper_emerald((char*) nm);
            if (nm) out[id] = nm;
        }
        free(seen);
    }
    *count = top;
    return out;
}

static struct pd_config cfg;
static struct pd_text text;
static struct pd_item_descs descs, nextDescs;
static char title[80];

void pd_secava_apply(struct pd_game* g) {
    if (!d.active || !g->cfg || g->cfg->gb) return;
    if (g->cfg == &cfg) return; // already applied to this game
    release();
    cfg = *g->cfg;
    const struct pd_text* base = cfg.text;
    if (base) text = *base;
    else memset(&text, 0, sizeof text);
    bool emerald = g->kind == PD_GAME_EMERALD;
    int n;
    // Species: the hack's names (else retail's), the translation's over them.
    const char** sp = names_for(g, K_SPECIES, base && base->species ? base->species : pd_species_names,
                                base && base->species ? base->speciesCount : pd_species_names_count, &n);
    if (sp) { text.species = sp; text.speciesCount = n; }
    const char** it = names_for(g, K_ITEMS, base && base->items ? base->items : emerald ? pd_item_names_emerald : pd_item_names_firered,
                                base && base->items ? base->itemsCount : emerald ? pd_item_names_emerald_count : pd_item_names_firered_count, &n);
    if (it) { text.items = it; text.itemsCount = n; }
    const struct pd_move_info* bm = base && base->moves ? base->moves : pd_moves;
    int bmc = base && base->moves ? base->movesCount : pd_moves_count;
    const char** mvn = names_for(g, K_MOVES, NULL, 0, &n);
    struct pd_move_info* mv = own(calloc((size_t) bmc, sizeof *mv));
    if (mv) {
        for (int i = 0; i < bmc; i++) {
            mv[i] = bm[i];
            if (mvn && i < n && mvn[i]) mv[i].name = mvn[i];
        }
        text.moves = mv;
        text.movesCount = bmc;
    }
    // Map sections: a FireRed 1.0 hack's region map reads its own (Spanish) names from the ROM already (mapsecsRom).
    if (!text.mapsecsRom) {
        const char* const* bmap = base && base->mapsecs ? base->mapsecs : emerald ? pd_mapsec_emerald : pd_mapsec_firered;
        int bmapn = base && base->mapsecs ? base->mapsecsCount : emerald ? pd_mapsec_emerald_count : pd_mapsec_firered_count;
        const char** ms = names_for(g, K_MAPSECS, bmap, bmapn, &n);
        if (ms) { text.mapsecs = ms; text.mapsecsCount = n; }
    }
    cfg.text = &text;
    if ((d.itemDescsBase || d.itemDescsNextBase) && cfg.itemDescs) {
        descs = *cfg.itemDescs;
        if (d.itemDescsBase) descs.base = d.itemDescsBase;
        if (d.itemDescsNextBase && descs.next) {
            nextDescs = *descs.next;
            nextDescs.base = d.itemDescsNextBase;
            descs.next = &nextDescs;
        }
        cfg.itemDescs = &descs;
    }
    for (int i = 0; i < d.overrides; i++) {
        const char* n = d.o[i].name;
        uint32_t v = d.o[i].value;
        if (!strcmp(n, "saveBlock1Ptr")) cfg.saveBlock1Ptr = v;
        else if (!strcmp(n, "saveBlock2Ptr")) cfg.saveBlock2Ptr = v;
        else if (!strcmp(n, "monIconTable")) cfg.monIconTable = v;
        else if (!strcmp(n, "monIconPaletteIndices")) cfg.monIconPaletteIndices = v;
        else if (!strcmp(n, "monIconPaletteTable")) cfg.monIconPaletteTable = v;
        else if (!strcmp(n, "itemIconTable")) cfg.itemIconTable = v;
        else if (!strcmp(n, "extraItemIconTable")) cfg.extraItemIconTable = v;
        else if (!strcmp(n, "pokedex.speciesInfo")) cfg.speciesInfo = v;
        else if (!strcmp(n, "pokedex.abilityNames")) cfg.abilityNames = v;
        else if (!strcmp(n, "pokedex.regionalOrder")) cfg.regionalOrder = v;
        else if (!strcmp(n, "monIconPalettes")) cfg.monIconPalettes = v;
        else if (!strcmp(n, "guide.trainers")) cfg.trainers = v;
        else if (!strcmp(n, "guide.wildHeaders")) cfg.wildHeaders = v;
        else if (!strcmp(n, "guide.altTrainers")) cfg.altTrainers[0] = v; // the first extra table (SoulGold has one)
    }
    g->cfg = &cfg;
    if (g->title) {
        snprintf(title, sizeof title, "%s (Español)", g->title);
        g->title = title;
    }
    g->language = 'S';
}
