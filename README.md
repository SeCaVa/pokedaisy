# PokeDaisy para Pokémon Boundless Black 2 en castellano

Fork de [PokeDaisy](https://gitlab.com/pokedaisy/pokedaisy) preparado para jugar a la
[traducción al castellano de Pokémon Boundless Black 2](https://github.com/SeCaVa/PokemonBoundlessBlack2-TraduccionCastellano)
con el acompañante de PokeDaisy en Android.

PokeDaisy es un emulador con un **acompañante en directo**: mientras juegas, lee la memoria del juego y te enseña tu
equipo, la mochila, el mapa, la Pokédex y la información del combate en la segunda pantalla (o en una ventana, si tu
dispositivo tiene una sola).

> Based on PokeDaisy by Lidor Itzhari - https://pokedaisy.com

## Qué cambia en este fork

- El acompañante de Boundless Black 2 funciona **solo con la traducción al castellano de SeCaVa**, desde la v0.65
  (sobre la versión 1.0.9 del hack). La versión en inglés del hack no se reconoce: para ella, usa el PokeDaisy oficial.
- La traducción lleva dentro de la ROM una ficha con las direcciones que necesita el acompañante. Por eso las versiones
  nuevas de la traducción, y las del hack en las que se base, funcionan sin tener que actualizar este fork.
- La app se llama **SeCaVa's PokeDaisy** y se instala **aparte** del PokeDaisy oficial, sin sustituirlo: puedes tener
  las dos a la vez. Cada una guarda sus propios juegos, partidas y ajustes.
- Si juegas con el **aleatorizador** de la traducción, el acompañante enseña los movimientos, habilidades, tipos,
  estadísticas y evoluciones tal y como han salido en tu partida.
- Si activas el **modo Nuzlocke** de la traducción, la pestaña NUZLOCKE enseña el de tu partida (las zonas ya usadas y
  sus reglas) y el Nuzlocke propio de PokeDaisy se apaga para que no choquen.
- Solo se compila la app de **Android**. Boundless es un juego de Nintendo DS y la versión de PokeDaisy para 3DS no
  puede emular juegos de DS.

Todo lo demás es el PokeDaisy de siempre.

## Cómo jugar

1. Consigue tu propia copia de **Pokémon Black Version 2 (USA, Europe)** (NDSi Enhanced, CRC32 `D4427FD1`). Aquí no se
   distribuyen ROMs.
2. Descarga el parche `.bps` de la
   [última versión de la traducción](https://github.com/SeCaVa/PokemonBoundlessBlack2-TraduccionCastellano/releases/latest)
   y aplícalo con el [parcheador web de SeCaVa](https://secava.github.io/secava-parcheador/).
3. Instala el APK de este fork en tu dispositivo Android (Android 8.0 o posterior) desde la sección
   [Releases](../../releases).
4. Abre el `.nds` parcheado desde PokeDaisy. El acompañante aparece solo.

## El acompañante en Boundless

- **Equipo** y **mochila**, con los Pokémon, movimientos, objetos y tipos que añade el hack (Hada incluido).
- **Combate**: enfrentamientos, el equipo rival y botones para jugar el turno.
- **Mapa**: Teselia y Johto, con VUELO a las ciudades que ya has visitado.
- **Pokédex** nacional hasta el n.º 1025, con las especies que añade el hack.
- Sin GUÍA por ahora: el hack tiene sus propios entrenadores y Pokémon salvajes.

## Compilar desde el código

Mira [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) (en inglés). La integración continua de este repositorio compila el APK
de depuración en cada cambio.

## Licencia y créditos

- PokeDaisy es obra de Lidor Itzhari y de todas las personas que han contribuido a él. Es software libre bajo la
  [GNU GPL v3](LICENSE), con un [término adicional](NOTICE): quien lo comparta, o comparta algo hecho a partir de él,
  debe mantener el crédito «Based on PokeDaisy by Lidor Itzhari - https://pokedaisy.com». Este fork sigue la misma
  licencia.
- Las licencias de los componentes que incluye (mGBA, melonDS, rcheevos, fuentes, shaders…) están en [NOTICE](NOTICE).
- Pokémon Boundless Black 2 es obra de **magickappy**. Traducción al castellano: **SeCaVa**.
- Proyecto de fans, sin relación con Nintendo, Game Freak, Creatures Inc. ni The Pokémon Company. Pokémon y los
  nombres relacionados son marcas de sus dueños. No se incluyen juegos, BIOS ni gráficos de los juegos.

## Apoya la traducción

- Ko-fi: https://ko-fi.com/secava
- Patreon: https://www.patreon.com/secava
- GitHub Sponsors: https://github.com/sponsors/SeCaVa
