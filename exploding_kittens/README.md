# Exploding Kittens

A console version of the card game Exploding Kittens for 2 to 5 players, against bots or over a network. Written in **Kotlin** with **coroutines**.

This is an unofficial student project, not connected to the makers of the original game.

## What it looks like

```
━━━━━━━━━━ Your turn, player 0 (1 to take) ━━━━━━━━━━
Your hand: Defuse, TacoCat (no effect), SeeTheFuture, 2 × RainbowRalphingCat (no effect), Cattermelon (no effect)
Opponents: player 1 (3 cards), player 2 (6 cards)
Cards in the deck: 23
What do you want to do?
  1. Pass: draw a card and end your turn
  2. SeeTheFuture
  3. 2 × RainbowRalphingCat
YOU drew a card
You drew an Exploding Kitten, your Defuse saves you
```

## Design

The main goal was a design where new cards and new kinds of players don't require changes to the game itself.

| Module | Purpose |
|---|---|
| [`core`](core) | Turns, drawing and the Nope window. Depends on no other module |
| [`base-game`](base-game) | The cards of the base game and their rules |
| [`bots`](bots) | A bot that picks random legal moves |
| [`network`](network) | Playing over sockets with JSON messages |
| [`app`](app) | Console, menu and putting a game together |

- **Card packs are plugins.** The app finds them with Java's `ServiceLoader`, so an expansion can be added without changing `core` or `app`. The base game is loaded the same way.
- **People, bots and remote players share one interface.** The game can't tell them apart. If a remote player disconnects, a bot takes over their seat.
- **Only legal moves are offered.** Card rules list the possible plays and the game accepts nothing else, so no player or client can cheat with an illegal move.
- **Nope without locks.** After a card is played, the other players have five seconds to stop it. They are asked in parallel, but only one coroutine changes the game.

## Tests

267 unit and integration tests cover the rules, the bots and the network, including whole games played through the network layer.

## Running it

Requires JDK 21.

```bash
./gradlew installDist
./app/build/install/app/bin/app   # play
./gradlew test                    # run the tests
```
