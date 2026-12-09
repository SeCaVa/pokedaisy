#ifndef PD_HYPER_EMERALD_H
#define PD_HYPER_EMERALD_H

struct pd_game;

// Pokémon Hyper Emerald (English, v2.0): once its config is chosen, the config with its own names and tables read from
// its ROM (the app's HyperEmerald.kt). Nothing for any other ROM.
void pd_hyper_emerald_apply(struct pd_game* g);

#endif
