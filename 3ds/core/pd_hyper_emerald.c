// Pokémon Hyper Emerald (Lost Artifacts v5.7 with the QoL patch v2.0, English): the app's HyperEmerald.kt. Retail
// Emerald edited in place, so retail's RAM (PD_CONFIG_HYPER_EMERALD, gamedata/gen3/hacks/hyper_emerald.toml), but its
// names, species types, moves, items, type chart, gender ratios and map sections are its own: read from the ROM when it
// starts, at the addresses HyperEmerald.kt reads, and handed to the companion as a pd_text (SeCaVa's Spanish
// translation then lays its names over them, pd_secava.c).
#include "pd_hyper_emerald.h"

#include <stdlib.h>
#include <string.h>

#include "pd_configs_gen.h"
#include "pd_game.h"
#include "pd_secava.h"
#include "pd_tables.h"

#define HE_SHA1 "fb949e029125f05960bbf14cd244165f56830d6a"

#define SPECIES 0x09AD6580u
#define SPECIES_COUNT 1408
#define SPECIES_LEN 11
#define BASE_STATS 0x09AC0000u
#define BASE_STRIDE 28
#define MOVES 0x09AB2EC4u
#define MOVE_COUNT 986
#define MOVE_LEN 13
#define BATTLE_MOVES 0x09D86419u
#define MOVE_STRIDE 12
#define ITEMS 0x08FC2C7Cu
#define ITEM_COUNT 900
#define ITEM_STRIDE 44
#define ITEM_LEN 14
#define TYPE_MATRIX 0x09D76E88u
#define MATRIX_TYPES 19
#define MATRIX_FAIRY 18
#define FAIRY 23
#define REGION_MAP_ENTRIES 0x085A147Cu
#define MAPSECS 0xD5
#define MAPSEC_LEN 24

static const char* const TYPE_NAMES[24] = {
    "Normal", "Fighting", "Flying", "Poison", "Ground", "Rock", "Bug", "Ghost", "Steel", "???",
    "Fire", "Water", "Grass", "Electric", "Psychic", "Ice", "Dragon", "Dark",
    [FAIRY] = "Fairy",
};

static char* strings;
static size_t stringsUsed, stringsCap;
static const char** species;
static const char** items;
static const char** mapsecs;
static struct pd_move_info* moves;
static uint8_t (*types)[2];
static uint8_t* ratios;
static struct pd_type_pair chart[MATRIX_TYPES * MATRIX_TYPES];
static struct pd_text text;
static struct pd_config cfg;
static bool built;

// The name at addr as UTF-8 in the string pool (offsets until the pool stops moving), or -1.
static long name_at(const struct pd_game* g, uint32_t addr, int max) {
    const uint8_t* s = pd_rom_at(g, addr, (size_t) max);
    if (!s) return -1;
    char out[96];
    size_t n = 0;
    bool letter = false;
    for (int i = 0; i < max && s[i] != 0xFF; i++) {
        const char* c = pd_secava_glyph(s[i]);
        if (!c) return -1;
        size_t l = strlen(c);
        if (n + l + 1 > sizeof out) return -1;
        if (*c == ' ' && l == 1 && (!n || out[n - 1] == ' ')) continue;
        memcpy(out + n, c, l);
        n += l;
        letter |= (s[i] >= 0xBB && s[i] <= 0xEE) || s[i] < 0x30;
    }
    while (n && out[n - 1] == ' ') n--;
    if (!n || !letter) return -1;
    if (stringsUsed + n + 1 > stringsCap) {
        size_t cap = stringsCap ? stringsCap * 2 : 65536;
        char* p = realloc(strings, cap);
        if (!p) return -1;
        strings = p;
        stringsCap = cap;
    }
    long at = (long) stringsUsed;
    memcpy(strings + stringsUsed, out, n);
    strings[stringsUsed + n] = 0;
    stringsUsed += n + 1;
    return at;
}

// A table of names by id: offsets first (the pool may move), pointers once it's complete.
static const char** names(const struct pd_game* g, uint32_t base, int count, int stride, int len, long* offs) {
    for (int i = 0; i < count; i++) offs[i] = i ? name_at(g, base + (uint32_t) (i * stride), len) : -1;
    return calloc((size_t) count, sizeof(char*));
}

static void fill(const char** out, const long* offs, int count) {
    for (int i = 0; out && i < count; i++) out[i] = offs[i] >= 0 ? strings + offs[i] : NULL;
}

static bool build(const struct pd_game* g) {
    long* so = malloc(SPECIES_COUNT * sizeof(long));
    long* mo = malloc(MOVE_COUNT * sizeof(long));
    long* io = malloc(ITEM_COUNT * sizeof(long));
    long* po = malloc(MAPSECS * sizeof(long));
    bool ok = so && mo && io && po;
    if (ok) {
        species = names(g, SPECIES, SPECIES_COUNT, SPECIES_LEN, SPECIES_LEN, so);
        long* moveNames = mo;
        for (int i = 0; i < MOVE_COUNT; i++) moveNames[i] = i ? name_at(g, MOVES + (uint32_t) (i * MOVE_LEN), MOVE_LEN) : -1;
        items = names(g, ITEMS, ITEM_COUNT, ITEM_STRIDE, ITEM_LEN, io);
        mapsecs = calloc(MAPSECS, sizeof(char*));
        const uint8_t* e = pd_rom_at(g, REGION_MAP_ENTRIES, MAPSECS * 8);
        for (int k = 0; k < MAPSECS; k++) {
            po[k] = -1;
            if (!e) continue;
            const uint8_t* q = e + k * 8 + 4;
            uint32_t p = (uint32_t) q[0] | (uint32_t) q[1] << 8 | (uint32_t) q[2] << 16 | (uint32_t) q[3] << 24;
            if (p >= 0x08000000u && p <= 0x09FFFFFFu) po[k] = name_at(g, p, MAPSEC_LEN);
        }
        moves = calloc(MOVE_COUNT, sizeof *moves);
        types = calloc(SPECIES_COUNT, sizeof *types);
        ratios = calloc(SPECIES_COUNT, 1);
        ok = species && items && mapsecs && moves && types && ratios;
    }
    if (ok) {
        fill(species, so, SPECIES_COUNT);
        fill(items, io, ITEM_COUNT);
        fill(mapsecs, po, MAPSECS);
        const uint8_t* bm = pd_rom_at(g, BATTLE_MOVES, MOVE_COUNT * MOVE_STRIDE);
        for (int m = 1; m < MOVE_COUNT; m++) {
            moves[m].name = mo[m] >= 0 ? strings + mo[m] : m < pd_moves_count ? pd_moves[m].name : NULL;
            moves[m].type = bm ? bm[m * MOVE_STRIDE + 2] : m < pd_moves_count ? pd_moves[m].type : 0;
            moves[m].power = bm ? bm[m * MOVE_STRIDE + 1] : m < pd_moves_count ? pd_moves[m].power : 0;
        }
        const uint8_t* b = pd_rom_at(g, BASE_STATS, SPECIES_COUNT * BASE_STRIDE);
        for (int s = 0; b && s < SPECIES_COUNT; s++) {
            types[s][0] = b[s * BASE_STRIDE + 6];
            types[s][1] = b[s * BASE_STRIDE + 7];
            ratios[s] = b[s * BASE_STRIDE + 0x10];
        }
        int n = 0;
        const uint8_t* mx = pd_rom_at(g, TYPE_MATRIX, MATRIX_TYPES * MATRIX_TYPES);
        for (int a = 0; mx && a < MATRIX_TYPES; a++)
            for (int d = 0; d < MATRIX_TYPES; d++) {
                int pct = mx[a * MATRIX_TYPES + d] * 10;
                if (pct == 100) continue;
                chart[n++] = (struct pd_type_pair) { a == MATRIX_FAIRY ? FAIRY : a, d == MATRIX_FAIRY ? FAIRY : d, pct };
            }
        text = (struct pd_text) {
            .species = species, .speciesCount = SPECIES_COUNT,
            .items = items, .itemsCount = ITEM_COUNT,
            .moves = moves, .movesCount = MOVE_COUNT,
            .typeNames = TYPE_NAMES, .typeNamesCount = 24,
            .typeChart = chart, .typeChartCount = n,
            .speciesTypes = (const uint8_t (*)[2]) types, .speciesTypesCount = SPECIES_COUNT,
            .genderRatios = ratios, .genderRatiosCount = SPECIES_COUNT,
            .mapsecs = mapsecs, .mapsecsCount = MAPSECS,
        };
    }
    free(so);
    free(mo);
    free(io);
    free(po);
    return ok;
}

void pd_hyper_emerald_apply(struct pd_game* g) {
    if (!g->cfg || strcmp(g->sha1, HE_SHA1)) return;
    if (!built) {
        // The tables are its ROM's alone: read once, kept while the app runs (a few hundred KB).
        stringsUsed = 0;
        built = build(g);
        if (!built) return;
    }
    cfg = *g->cfg;
    cfg.text = &text;
    g->cfg = &cfg;
}
