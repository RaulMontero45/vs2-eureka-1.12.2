# What 1.0 needs

1.0 means: people can play on it for months without losing ships or worlds. This list comes from comparing every file of VS2 and Eureka
with the ports, and from reading the ports' own code for what can go wrong. 1.0 is released when everything here is done and tested in the game. Only what a test in the game has shown is ticked.

## Nothing gets lost

- [x] A damaged ships file no longer stops the world from opening: each save keeps a complete copy
- [x] Worlds of older versions open with all their ships
- [x] A game that is killed at any moment leaves no ship without its blocks, and no blocks twice
- [x] Making a ship or landing it works completely or not at all, also with blocks of other mods that fail
- [ ] Eureka counts helms, balloons and the rest again when its file is damaged or the mod was missing for a while *(written, its own test is missing)*
- [ ] Ships without blocks are cleaned up *(written, its own test is missing)*

## Nobody gets kicked, stuck or thrown out

- [ ] Riding horses, pigs and boats on ships on a server *(written, tested with a horse)*
- [x] A ship that disappears under a minecart rider
- [x] Item frames and minecarts on ships stay visible after dying
- [ ] Changing the dimension while a ship is being made *(written, its own test is missing)*
- [x] Leaving the helm of a fast ship
- [x] Waking up in a bed on a ship at any height
- [ ] An addon's error, or an addon's strange numbers, don't stop the physics or the server *(written, tested with errors)*
- [x] The first player who joins an opened world isn't sent away

## Like the originals

- [x] Beds, crystals and other explosions on ships hurt and push too
- [x] The camera behind the helm shows the whole ship
- [x] Who sits on a tilted ship tilts with it
- [ ] Far parts of big ships aren't cut off, and far chests and frames aren't drawn *(written, its own test is missing)*
- [ ] Rain splashes and sounds on decks *(written, tested that rain finds the deck)*
- [ ] Weights of balloons, and fluids of other mods *(written, its own test is missing)*
- [x] Anchors and ballast drop when broken by hand, every projectile pops balloons
- [ ] A setting for blocks that never become part of a ship *(written, its own test is missing)*
- [x] All of the originals' translations
- [ ] Eureka's blocks can be extended by addons *(written, its own test is missing)*

## Proven

- [ ] Hours of play without errors, growing memory or slowing down
- [x] Measured speed with many and with big ships
- [ ] Two weeks as a release candidate without a serious bug

### Measured so far

One computer plays and runs the world. The game needs to stay below 50 ms per tick.

| Ships | Per tick | Picture |
|---|---|---|
| None | 5 ms | 47 fps |
| 50 moving, 27 blocks each | 12 ms | 55 fps |
| 200 moving, 27 blocks each | 15 ms | 60 fps |
| One of 32768 blocks | 3 ms | 60 fps |

Making that big ship takes 0.3 seconds, and so does turning it back into blocks. The picture is limited to 60 fps.
