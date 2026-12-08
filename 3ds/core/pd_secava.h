#ifndef PD_SECAVA_H
#define PD_SECAVA_H

#include <stdbool.h>

struct pd_game;

// SeCaVa's Spanish translations of GBA ROM hacks (the app's SeCaVaGba.kt): a translation runs as the English hack it
// stands on, with the names read from its own ROM. Told by the descriptor it carries ("SeCaVa-PokeDaisy"), or, for a
// release out before it, by its SHA-1 (pd_secava_gen.c, from the app's SeCaVaGbaPublished.kt).

// After the ROM's hash is known: a translation's g->sha1 becomes the English hack's (its config, guide and look are
// that hack's from then on). True when it is one.
bool pd_secava_identify(struct pd_game* g);
// Once the config is chosen: the config with the translation's names (and the tables its build moved), its title in
// Spanish. Nothing for any other ROM.
void pd_secava_apply(struct pd_game* g);
// The English hack's SHA-1 for a published translation's own (the library's names), else NULL.
const char* pd_secava_base(const char* sha1);

// One byte of the ROMs' Western charset as UTF-8 (shared with pd_hyper_emerald.c), NULL when it isn't text.
#include <stdint.h>
const char* pd_secava_glyph(uint8_t c);

struct pd_secava_published { const char* sha1; const char* descriptor; };
extern const struct pd_secava_published pd_secava_published[];

#endif
